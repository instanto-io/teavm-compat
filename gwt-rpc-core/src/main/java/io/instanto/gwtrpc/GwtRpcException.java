package io.instanto.gwtrpc;

/** Base type for all GWT-RPC client failures. */
public class GwtRpcException extends RuntimeException {

  public GwtRpcException(String message) {
    super(message);
  }

  public GwtRpcException(String message, Throwable cause) {
    super(message, cause);
  }
}
