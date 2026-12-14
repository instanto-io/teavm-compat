package io.instanto.gwtrpc;

/** Raised when a GWT-RPC payload cannot be encoded or decoded. */
public class SerializationException extends GwtRpcException {

  public SerializationException(String message) {
    super(message);
  }

  public SerializationException(String message, Throwable cause) {
    super(message, cause);
  }
}
