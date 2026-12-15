package io.instanto.requestfactory.runtime;

import com.google.web.bindery.event.shared.EventBus;
import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.ProxySerializer;
import com.google.web.bindery.requestfactory.shared.ProxyStore;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.RequestTransport;
import io.instanto.requestfactory.client.RfClient;
import java.util.Map;

/** Base class for generated RequestFactory implementations. */
public class RfRequestFactoryBase implements RequestFactory {

  private final String factoryToken;
  private final RfRuntime runtime;
  private EventBus eventBus;
  private RequestTransport requestTransport;

  public RfRequestFactoryBase(String factoryToken) {
    this(factoryToken, new RfRuntime(null));
  }

  public RfRequestFactoryBase(String factoryToken, RfRuntime runtime) {
    this.factoryToken = factoryToken;
    this.runtime = runtime;
  }

  public String factoryToken() {
    return factoryToken;
  }

  public RfRuntime runtime() {
    return runtime;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <P extends EntityProxy> Request<P> find(EntityProxyId<P> proxyId) {
    Map<String, Object> id = runtime.codec().encodeId(proxyId);
    return new RfRequestBase<P>(
        runtime,
        null,
        "?",
        java.util.Collections.singletonList(id),
        (response, index, decoded, codec) ->
            (P) codec.decodeReference(response.result(index), decoded));
  }

  @Override
  public EventBus getEventBus() {
    return eventBus;
  }

  @Override
  public String getHistoryToken(Class<? extends EntityProxy> clazz) {
    RfProxyFactory proxyFactory = runtime.registry().forClass(clazz);
    return proxyFactory == null ? clazz.getName() : proxyFactory.typeToken();
  }

  @Override
  public String getHistoryToken(EntityProxyId<?> proxy) {
    return proxy.toString();
  }

  @Override
  public Class<? extends EntityProxy> getProxyClass(String historyToken) {
    String type = typePart(historyToken);
    RfProxyFactory proxyFactory = runtime.registry().forToken(type);
    if (proxyFactory == null) {
      proxyFactory = runtime.registry().forClassName(type);
    }
    if (proxyFactory == null) {
      throw new IllegalArgumentException("Unknown proxy history token " + historyToken);
    }
    return proxyFactory.proxyClass().asSubclass(EntityProxy.class);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends EntityProxy> EntityProxyId<T> getProxyId(String historyToken) {
    int persisted = historyToken.indexOf("@0@");
    int ephemeral = historyToken.indexOf("@1@");
    int synthetic = historyToken.indexOf("@2@");
    int index = persisted >= 0 ? persisted : (ephemeral >= 0 ? ephemeral : synthetic);
    if (index < 0) {
      throw new IllegalArgumentException("Not a proxy history token: " + historyToken);
    }
    String id = historyToken.substring(0, index);
    String type = historyToken.substring(index + 3);
    RfProxyFactory proxyFactory = runtime.registry().forToken(type);
    if (proxyFactory == null) {
      proxyFactory = runtime.registry().forClassName(type);
    }
    if (proxyFactory == null) {
      throw new IllegalArgumentException("Unknown proxy history token " + historyToken);
    }
    Class<? extends EntityProxy> proxyClass =
        proxyFactory.proxyClass().asSubclass(EntityProxy.class);
    if (persisted >= 0) {
      return (EntityProxyId<T>) new RfProxyId(proxyClass, proxyFactory.typeToken(), id, null, null);
    }
    if (ephemeral >= 0) {
      return (EntityProxyId<T>)
          new RfProxyId(proxyClass, proxyFactory.typeToken(), null, Integer.valueOf(id), null);
    }
    throw new IllegalArgumentException("Synthetic proxy ids are not history tokens");
  }

  @Override
  public RequestTransport getRequestTransport() {
    return requestTransport;
  }

  @Override
  public ProxySerializer getSerializer(ProxyStore store) {
    return new RfProxySerializer(runtime, store);
  }

  @Override
  public void initialize(EventBus eventBus) {
    this.eventBus = eventBus;
  }

  @Override
  public void initialize(EventBus eventBus, RequestTransport transport) {
    this.eventBus = eventBus;
    this.requestTransport = transport;
    if (transport != null) {
      runtime.client(new RfClient("", factoryToken, new RfTransportAdapter(transport)));
    }
  }

  private static String typePart(String historyToken) {
    int persisted = historyToken.indexOf("@0@");
    int ephemeral = historyToken.indexOf("@1@");
    int synthetic = historyToken.indexOf("@2@");
    int index = persisted >= 0 ? persisted : (ephemeral >= 0 ? ephemeral : synthetic);
    return index < 0 ? historyToken : historyToken.substring(index + 3);
  }
}
