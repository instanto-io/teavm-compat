package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.BaseProxy;
import com.google.web.bindery.requestfactory.shared.InstanceRequest;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runtime implementation of a generated instance request (for example persist). */
public class RfInstanceRequestBase<P extends BaseProxy, T> implements InstanceRequest<P, T> {

  private final RfRuntime runtime;
  private final RequestContext context;
  private final String operation;
  private final List<Object> arguments;
  private final RfResultDecoder<T> decoder;

  public RfInstanceRequestBase(
      RfRuntime runtime,
      RequestContext context,
      String operation,
      List<Object> arguments,
      RfResultDecoder<T> decoder) {
    this.runtime = runtime;
    this.context = context;
    this.operation = operation;
    this.arguments = arguments == null ? new ArrayList<>() : new ArrayList<>(arguments);
    this.decoder = decoder;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Request<T> using(P instanceObject) {
    if (!(instanceObject instanceof RfProxy)) {
      throw new IllegalArgumentException("Not a generated proxy: " + instanceObject);
    }
    RfProxy proxy = (RfProxy) instanceObject;
    if (proxy.clientId() == null && proxy.serverId() == null) {
      proxy.clientId(runtime.nextClientId());
    }
    String writeOperation = proxy.serverId() == null ? "PERSIST" : "UPDATE";
    Map<String, Object> id = runtime.codec().encodeId(proxy);
    List<Object> parameters = new ArrayList<>();
    parameters.add(id);
    parameters.addAll(arguments);
    RfRequestBase<T> request =
        new RfRequestBase<>(runtime, context, operation, parameters, decoder);
    request.withRootOperation(proxy, writeOperation);
    return request;
  }
}
