package io.instanto.gwtrpc.server;

import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.SerializationStreamReader;

/**
 * Calls one {@code RemoteService} implementation without reflection. {@code gwt-rpc-codegen}
 * generates {@code <Service>_GwtRpcDispatcher} for every service interface; it takes the
 * implementation in its constructor.
 *
 * <pre>
 * GwtRpcServer server = new GwtRpcServer(policies, new EchoService_GwtRpcDispatcher(new EchoServiceBean()));
 * </pre>
 */
public interface RpcDispatcher {

  /** Binary name of the service interface, as a client sends it. */
  String serviceInterface();

  /** Installs the serializers for every type the service's methods can carry. */
  void registerSerializers(SerializationRegistry registry);

  /**
   * Reads the parameters, calls the method and captures its result.
   *
   * <p>Parameter decoding failures propagate (as {@link io.instanto.gwtrpc.SerializationException}
   * or {@link ClassCastException}); anything the implementation throws is returned in the outcome.
   *
   * @param methodName the method name from the request
   * @param parameterTypes the parameter type names from the request, such as {@code I} or {@code
   *     java.lang.String}
   * @param parameters a reader positioned at the first parameter value
   * @return the outcome, or {@code null} if the interface has no such method
   */
  RpcOutcome invoke(
      String methodName, String[] parameterTypes, SerializationStreamReader parameters);

  /** The dispatch key for a method: {@code name(type,type)} with wire type names. */
  static String key(String methodName, String[] parameterTypes) {
    StringBuilder key = new StringBuilder(methodName).append('(');
    for (int i = 0; i < parameterTypes.length; i++) {
      if (i > 0) {
        key.append(',');
      }
      key.append(parameterTypes[i]);
    }
    return key.append(')').toString();
  }
}
