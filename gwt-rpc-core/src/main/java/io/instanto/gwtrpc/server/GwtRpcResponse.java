package io.instanto.gwtrpc.server;

/**
 * The HTTP answer to one GWT-RPC call, independent of any servlet API.
 *
 * <p>Status 200 carries a {@code //OK} or {@code //EX} body with content type {@link
 * #JSON_CONTENT_TYPE}. Status 500 carries GWT's generic failure text with content type {@code
 * text/plain}; {@link #failure()} holds the cause, which the host should log and never send.
 */
public final class GwtRpcResponse {

  public static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";
  public static final String TEXT_CONTENT_TYPE = "text/plain";
  public static final String GENERIC_FAILURE_MESSAGE =
      "The call failed on the server; see server log for details";

  private final int status;
  private final String body;
  private final Throwable failure;

  private GwtRpcResponse(int status, String body, Throwable failure) {
    this.status = status;
    this.body = body;
    this.failure = failure;
  }

  static GwtRpcResponse ok(String body) {
    return new GwtRpcResponse(200, body, null);
  }

  /** A {@code //EX} answer to a request the server could not read; the cause is worth logging. */
  static GwtRpcResponse incompatible(String body, Throwable cause) {
    return new GwtRpcResponse(200, body, cause);
  }

  static GwtRpcResponse unexpected(Throwable failure) {
    return new GwtRpcResponse(500, GENERIC_FAILURE_MESSAGE, failure);
  }

  public int status() {
    return status;
  }

  public String contentType() {
    return status == 200 ? JSON_CONTENT_TYPE : TEXT_CONTENT_TYPE;
  }

  public String body() {
    return body;
  }

  /**
   * For status 500, the failure behind the generic message. For status 200, the reason a request
   * was answered with an {@code IncompatibleRemoteServiceException}, or {@code null}.
   */
  public Throwable failure() {
    return failure;
  }
}
