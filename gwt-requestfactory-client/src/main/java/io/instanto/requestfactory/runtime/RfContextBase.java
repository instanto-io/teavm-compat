package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.BaseProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyChange;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import com.google.web.bindery.requestfactory.shared.WriteOperation;
import io.instanto.requestfactory.client.RfClient;
import io.instanto.requestfactory.client.RfRequest;
import io.instanto.requestfactory.client.RfResponse;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Base class for generated RequestContext implementations. */
public class RfContextBase implements RequestContext {

  protected final RfRuntime runtime;
  protected final RfRequestFactoryBase factory;

  private final List<RfRequestBase<?>> pending = new ArrayList<>();
  private final List<RfProxy> changed = new ArrayList<>();
  private Receiver<Void> contextReceiver;

  public RfContextBase(RfRuntime runtime, RfRequestFactoryBase factory) {
    this.runtime = runtime;
    this.factory = factory;
  }

  public RfRuntime runtime() {
    return runtime;
  }

  void enqueue(RfRequestBase<?> request) {
    pending.add(request);
  }

  @Override
  public <T extends RequestContext> T append(T other) {
    if (other instanceof RfContextBase) {
      RfContextBase source = (RfContextBase) other;
      pending.addAll(source.pending);
      changed.addAll(source.changed);
      source.pending.clear();
      source.changed.clear();
    }
    return other;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends BaseProxy> T create(Class<T> clazz) {
    RfProxyFactory proxyFactory = runtime.registry().forClass(clazz);
    if (proxyFactory == null) {
      throw new IllegalStateException("No proxy factory registered for " + clazz.getName());
    }
    RfProxy proxy = proxyFactory.create();
    proxy.clientId(runtime.nextClientId());
    changed.add(proxy);
    return (T) proxy;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends BaseProxy> T edit(T object) {
    if (!(object instanceof RfProxy)) {
      throw new IllegalArgumentException("Not a generated proxy: " + object);
    }
    RfProxy copy = ((RfProxy) object).copy();
    if (copy.clientId() == null && copy.serverId() == null) {
      copy.clientId(runtime.nextClientId());
    }
    changed.add(copy);
    return (T) copy;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <P extends EntityProxy> Request<P> find(EntityProxyId<P> proxyId) {
    Map<String, Object> id = runtime.codec().encodeId(proxyId);
    return new RfRequestBase<P>(
        runtime,
        this,
        "?",
        java.util.Collections.singletonList(id),
        (response, index, decoded, codec) ->
            (P) codec.decodeReference(response.result(index), decoded));
  }

  @Override
  public void fire() {
    fire(null);
  }

  @Override
  public void fire(Receiver<Void> receiver) {
    contextReceiver = receiver;
    flush();
  }

  void flush() {
    List<RfRequestBase<?>> batch = new ArrayList<>(pending);
    List<RfProxy> changedBatch = new ArrayList<>(changed);
    pending.clear();
    changed.clear();
    Receiver<Void> receiver = contextReceiver;
    contextReceiver = null;

    if (batch.isEmpty() && !hasDirtyEntity(changedBatch)) {
      if (receiver != null) {
        receiver.onSuccess(null);
      }
      return;
    }
    sendBatch(batch, changedBatch, receiver);
  }

  void sendBatch(
      List<RfRequestBase<?>> requests, List<RfProxy> changedProxies, Receiver<Void> receiver) {
    RfRequest request = runtime.client().newRequest();
    List<RfProxy> sent = new ArrayList<>();
    boolean hasOperations = false;

    for (RfProxy proxy : changedProxies) {
      if (proxy.entity() && proxy.dirty()) {
        hasOperations |=
            addOperations(request, proxy, proxy.serverId() == null ? "PERSIST" : "UPDATE", sent);
      }
    }

    boolean hasInvocations = false;
    for (RfRequestBase<?> pendingRequest : requests) {
      RfProxy root = pendingRequest.rootProxy();
      if (root != null) {
        hasOperations |= addOperations(request, root, pendingRequest.writeOperation(), sent);
      }
      List<Object> encodedParameters = new ArrayList<>();
      for (Object parameter : pendingRequest.parameters()) {
        hasOperations |= addParameterOperations(request, parameter, sent);
        encodedParameters.add(runtime.codec().encodeValue(parameter));
      }
      request.invoke(pendingRequest.operation(), encodedParameters, pendingRequest.propertyRefs());
      hasInvocations = true;
    }

    if (!hasOperations && !hasInvocations) {
      if (receiver != null) {
        receiver.onSuccess(null);
      }
      return;
    }

    runtime
        .client()
        .fire(
            request,
            new RfClient.Callback() {
              @Override
              public void onSuccess(RfResponse response) {
                if (response.hasGeneralFailure()) {
                  fail(requests, receiver, new ServerFailure(response.failureMessage()));
                  return;
                }
                if (!response.violations().isEmpty()) {
                  violate(requests, receiver, violations(response, sent));
                  return;
                }

                RfCodec.Decoded decoded = runtime.codec().decodeOperations(response);
                applyReturnedState(response, sent);
                fireEntityChanges(response, decoded);

                for (int i = 0; i < requests.size(); i++) {
                  RfRequestBase<?> pendingRequest = requests.get(i);
                  Receiver<?> target = pendingRequest.receiver();
                  if (target == null) {
                    continue;
                  }
                  if (!response.success(i)) {
                    callFailure(target, invocationFailure(response.result(i)));
                    continue;
                  }
                  try {
                    Object value =
                        pendingRequest.decoder() == null
                            ? null
                            : pendingRequest
                                .decoder()
                                .decode(response, i, decoded, runtime.codec());
                    callSuccess(target, value);
                  } catch (RuntimeException e) {
                    callFailure(
                        target,
                        new ServerFailure(e.getMessage() == null ? e.toString() : e.getMessage()));
                  }
                }
                if (receiver != null) {
                  receiver.onSuccess(null);
                }
              }

              @Override
              public void onFailure(Throwable failure) {
                fail(
                    requests,
                    receiver,
                    new ServerFailure(
                        failure.getMessage() == null ? failure.toString() : failure.getMessage()));
              }
            });
  }

  private boolean addOperations(
      RfRequest request, RfProxy root, String writeOperation, List<RfProxy> sent) {
    List<Map<String, Object>> operations =
        runtime.codec().encodeOperations(root, writeOperation, sent);
    for (Map<String, Object> operation : operations) {
      request.operation(operation);
    }
    return !operations.isEmpty();
  }

  private boolean addParameterOperations(RfRequest request, Object value, List<RfProxy> sent) {
    if (value instanceof RfProxy) {
      RfProxy proxy = (RfProxy) value;
      if (proxy.entity() && proxy.dirty()) {
        return addOperations(request, proxy, "UPDATE", sent);
      }
      return false;
    }
    boolean added = false;
    if (value instanceof Iterable) {
      for (Object item : (Iterable<?>) value) {
        added |= addParameterOperations(request, item, sent);
      }
    } else if (value instanceof Map) {
      for (Object item : ((Map<?, ?>) value).values()) {
        added |= addParameterOperations(request, item, sent);
      }
    }
    return added;
  }

  private boolean hasDirtyEntity(List<RfProxy> proxies) {
    for (RfProxy proxy : proxies) {
      if (proxy.entity() && proxy.dirty()) {
        return true;
      }
    }
    return false;
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private void fireEntityChanges(RfResponse response, RfCodec.Decoded decoded) {
    if (factory == null || factory.getEventBus() == null) {
      return;
    }
    for (Object value : response.operations()) {
      if (!(value instanceof Map)) {
        continue;
      }
      Map<?, ?> operation = (Map<?, ?>) value;
      String write = string(operation.get("O"));
      if (write == null) {
        continue;
      }
      WriteOperation writeOperation;
      try {
        writeOperation = WriteOperation.valueOf(write);
      } catch (IllegalArgumentException unknownOperation) {
        continue;
      }
      String token = string(operation.get("T"));
      String serverId = string(operation.get("S"));
      Integer clientId = integer(operation.get("C"));
      Integer syntheticId = integer(operation.get("Y"));
      RfProxy proxy = decoded.get(token, serverId, clientId, syntheticId);
      if (proxy == null && token != null) {
        RfProxyFactory proxyFactory = runtime.registry().forToken(token);
        if (proxyFactory != null) {
          proxy = proxyFactory.create();
          proxy.serverId(serverId);
          proxy.clientId(clientId);
          proxy.syntheticId(syntheticId);
          proxy.version(string(operation.get("V")));
        }
      }
      if (proxy == null || !proxy.entity()) {
        continue;
      }
      EntityProxyChange event = new EntityProxyChange((EntityProxy) proxy, writeOperation);
      factory.getEventBus().fireEventFromSource(event, proxy.proxyClass());
    }
  }

  private static Integer integer(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    return Integer.valueOf(value.toString());
  }

  private void applyReturnedState(RfResponse response, List<RfProxy> sent) {
    for (Object value : response.operations()) {
      if (!(value instanceof Map)) {
        continue;
      }
      Map<?, ?> operation = (Map<?, ?>) value;
      Object serverId = operation.get("S");
      Object clientId = operation.get("C");
      Object syntheticId = operation.get("Y");
      Object version = operation.get("V");
      for (RfProxy proxy : sent) {
        boolean matches = serverId != null && serverId.equals(proxy.serverId());
        if (!matches && proxy.serverId() == null && serverId != null) {
          matches =
              (clientId != null && clientId.equals(proxy.clientId()))
                  || (syntheticId != null && syntheticId.equals(proxy.syntheticId()));
        }
        if (!matches) {
          continue;
        }
        if (proxy.serverId() == null && serverId != null) {
          proxy.serverId(serverId.toString());
        }
        if (version != null) {
          proxy.version(version.toString());
        }
      }
    }
    for (RfProxy proxy : sent) {
      if (proxy != null) {
        proxy.dirty(false);
      }
    }
  }

  private Set<javax.validation.ConstraintViolation<?>> violations(
      RfResponse response, List<RfProxy> sent) {
    Set<javax.validation.ConstraintViolation<?>> violations = new LinkedHashSet<>();
    for (Object value : response.violations()) {
      if (!(value instanceof Map)) {
        continue;
      }
      Map<?, ?> violation = (Map<?, ?>) value;
      RfProxy root = resolveProxy(violation.get("R"), sent);
      RfProxy leaf = resolveProxy(violation.get("L"), sent);
      violations.add(
          new RfConstraintViolation(
              string(violation.get("M")),
              string(violation.get("T")),
              string(violation.get("P")),
              root,
              leaf,
              root == null ? null : root.proxyClass()));
    }
    return violations;
  }

  private RfProxy resolveProxy(Object rawId, List<RfProxy> sent) {
    if (!(rawId instanceof Map)) {
      return null;
    }
    Map<?, ?> id = (Map<?, ?>) rawId;
    String token = string(id.get("T"));
    String serverId = string(id.get("S"));
    Object clientId = id.get("C");
    Object syntheticId = id.get("Y");
    for (RfProxy proxy : sent) {
      if (proxy == null || (token != null && !token.equals(proxy.typeToken()))) {
        continue;
      }
      if (serverId != null && serverId.equals(proxy.serverId())) {
        return proxy;
      }
      if (syntheticId != null && syntheticId.equals(proxy.syntheticId())) {
        return proxy;
      }
      if (clientId != null && clientId.equals(proxy.clientId())) {
        return proxy;
      }
    }
    return null;
  }

  private void fail(
      List<RfRequestBase<?>> requests, Receiver<Void> context, ServerFailure failure) {
    for (RfRequestBase<?> request : requests) {
      if (request.receiver() != null) {
        callFailure(request.receiver(), failure);
      }
    }
    if (context != null) {
      context.onFailure(failure);
    }
  }

  private void violate(
      List<RfRequestBase<?>> requests,
      Receiver<Void> context,
      Set<javax.validation.ConstraintViolation<?>> violations) {
    for (RfRequestBase<?> request : requests) {
      if (request.receiver() != null) {
        request.receiver().onConstraintViolation(violations);
      }
    }
    if (context != null) {
      context.onConstraintViolation(violations);
    }
  }

  private ServerFailure invocationFailure(Object raw) {
    if (raw instanceof Map) {
      Map<?, ?> failure = (Map<?, ?>) raw;
      return new ServerFailure(
          string(failure.get("M")),
          string(failure.get("X")),
          string(failure.get("S")),
          Boolean.TRUE.equals(failure.get("F")));
    }
    return new ServerFailure(raw == null ? null : raw.toString());
  }

  @SuppressWarnings("unchecked")
  private static void callSuccess(Receiver<?> receiver, Object value) {
    ((Receiver<Object>) receiver).onSuccess(value);
  }

  private static void callFailure(Receiver<?> receiver, ServerFailure failure) {
    receiver.onFailure(failure);
  }

  private static String string(Object value) {
    return value == null ? null : value.toString();
  }

  @Override
  public RequestFactory getRequestFactory() {
    return factory;
  }

  @Override
  public boolean isChanged() {
    return !pending.isEmpty() || hasDirtyEntity(changed);
  }
}
