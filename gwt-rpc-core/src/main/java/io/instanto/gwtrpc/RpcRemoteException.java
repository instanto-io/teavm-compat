package io.instanto.gwtrpc;

/**
 * Encodes a {@code //EX} response returned by the server.
 *
 * <p>The server sends the declared exception value using the normal GWT serialization stream.
 * Callers that have a serializer for the declared exception type can obtain it from {@link
 * #value()}. When no serializer is registered the raw response is still available.
 */
public class RpcRemoteException extends GwtRpcException {

  private final String response;
  private final transient Object value;

  public RpcRemoteException(String response, Object value) {
    super(describe(value, response));
    this.response = response;
    this.value = value;
  }

  public RpcRemoteException(String response, Object value, Throwable cause) {
    super(describe(value, response), cause);
    this.response = response;
    this.value = value;
  }

  /** The complete {@code //EX...} response body. */
  public String response() {
    return response;
  }

  /** The decoded exception, or {@code null} if no serializer was available. */
  public Object value() {
    return value;
  }

  private static String describe(Object value, String response) {
    if (value instanceof Throwable) {
      Throwable throwable = (Throwable) value;
      return throwable.getClass().getName()
          + (throwable.getMessage() == null ? "" : ": " + throwable.getMessage());
    }
    return "GWT-RPC call failed: " + response;
  }
}
