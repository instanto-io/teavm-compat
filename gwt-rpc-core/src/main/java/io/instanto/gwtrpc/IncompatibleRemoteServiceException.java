package io.instanto.gwtrpc;

/**
 * Decoded form of GWT's {@code com.google.gwt.user.client.rpc.IncompatibleRemoteServiceException},
 * which a server returns when it cannot read a request: the client is out of date, the method does
 * not exist, or a type is not allowed by the serialization policy.
 *
 * <p>The built-in serializers register it under GWT's wire name, so a client receives it as the
 * {@link RpcRemoteException#value()} of a failed call.
 */
public class IncompatibleRemoteServiceException extends GwtRpcException {

  /** GWT's wire name for the exception. */
  public static final String TYPE_NAME =
      "com.google.gwt.user.client.rpc.IncompatibleRemoteServiceException";

  /** GWT's serialization signature for the exception; constant since GWT 2.0. */
  public static final String SIGNATURE = "3936916533";

  /** The text GWT's one-argument constructor wraps around a message. */
  private static final String OUT_OF_DATE =
      "This application is out of date, please click the refresh button on your browser.";

  public IncompatibleRemoteServiceException(String message) {
    super(message);
  }

  public IncompatibleRemoteServiceException(String message, Throwable cause) {
    super(message, cause);
  }

  /**
   * Formats a message the way GWT's {@code IncompatibleRemoteServiceException(String)} does, which
   * is the form a GWT server uses for version, flag, interface and method mismatches.
   */
  public static String outOfDate(String message) {
    return OUT_OF_DATE + " ( " + message + " )";
  }
}
