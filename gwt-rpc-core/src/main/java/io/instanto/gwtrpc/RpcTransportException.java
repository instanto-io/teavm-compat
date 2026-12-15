package io.instanto.gwtrpc;

/** Raised when the HTTP transport cannot complete a request. */
public class RpcTransportException extends GwtRpcException {

  public RpcTransportException(String message) {
    super(message);
  }

  public RpcTransportException(String message, Throwable cause) {
    super(message, cause);
  }
}
