package io.instanto.gwtrpc.browser;

import elemental2.dom.XMLHttpRequest;
import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.RpcHttpRequest;
import io.instanto.gwtrpc.RpcTransportException;
import java.util.Map;

/**
 * Sends GWT-RPC requests with the browser's asynchronous XHR API.
 *
 * <p>This class is compiled by TeaVM against {@code elemental2-compat}. It picks up the same
 * headers as GWT's own client, including {@code X-GWT-Permutation}, which GWT 2.11+ requires.
 *
 * <p>Timeouts, aborts and network errors all reach {@link Callback#onFailure(Throwable)} exactly
 * once. The default has no timeout and does not send credentials, matching XHR defaults.
 */
public final class XhrRpcTransport implements AsyncRpcTransport {
  private static final String CONTENT_TYPE = "text/x-gwt-rpc; charset=UTF-8";

  private final long timeoutMillis;
  private final boolean withCredentials;

  public XhrRpcTransport() {
    this(0L, false);
  }

  public XhrRpcTransport(long timeoutMillis) {
    this(timeoutMillis, false);
  }

  public XhrRpcTransport(long timeoutMillis, boolean withCredentials) {
    if (timeoutMillis < 0) {
      throw new IllegalArgumentException("timeoutMillis must not be negative");
    }
    this.timeoutMillis = timeoutMillis;
    this.withCredentials = withCredentials;
  }

  @Override
  public void post(RpcHttpRequest request, Callback callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    boolean[] settled = {false};
    try {
      xhr.open("POST", request.url(), true);
      xhr.withCredentials = withCredentials;
      if (timeoutMillis > 0) {
        xhr.timeout = (int) Math.min(Integer.MAX_VALUE, timeoutMillis);
      }
      boolean contentTypeSet = false;
      for (Map.Entry<String, String> header : request.headers().entrySet()) {
        if ("Content-Type".equalsIgnoreCase(header.getKey())) {
          contentTypeSet = true;
        }
        xhr.setRequestHeader(header.getKey(), header.getValue());
      }
      if (!contentTypeSet) {
        xhr.setRequestHeader("Content-Type", CONTENT_TYPE);
      }
      xhr.onload =
          event -> {
            if (settled[0]) {
              return;
            }
            settled[0] = true;
            if (xhr.status >= 200 && xhr.status < 300) {
              callback.onSuccess(xhr.responseText);
            } else {
              callback.onFailure(
                  new RpcTransportException(
                      "GWT-RPC HTTP "
                          + xhr.status
                          + " "
                          + xhr.statusText
                          + " from "
                          + request.url()));
            }
          };
      xhr.onerror =
          event -> {
            failOnce(
                settled,
                callback,
                new RpcTransportException("Network error calling " + request.url()));
            return null;
          };
      xhr.onabort =
          event ->
              failOnce(
                  settled,
                  callback,
                  new RpcTransportException("GWT-RPC request aborted for " + request.url()));
      xhr.ontimeout =
          event ->
              failOnce(
                  settled,
                  callback,
                  new RpcTransportException(
                      "GWT-RPC request timed out after "
                          + timeoutMillis
                          + " ms calling "
                          + request.url()));
      xhr.send(request.body());
    } catch (RuntimeException e) {
      failOnce(
          settled,
          callback,
          new RpcTransportException("Could not send GWT-RPC request to " + request.url(), e));
    }
  }

  private static void failOnce(boolean[] settled, Callback callback, Throwable failure) {
    if (settled[0]) {
      return;
    }
    settled[0] = true;
    callback.onFailure(failure);
  }
}
