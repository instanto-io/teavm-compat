package io.instanto.requestfactory.browser;

import elemental2.dom.XMLHttpRequest;
import io.instanto.requestfactory.client.RfTransport;

/**
 * Sends RequestFactory payloads with the browser's asynchronous XHR API.
 *
 * <p>This is the production transport for TeaVM clients. It posts the standard RequestFactory JSON
 * payload to the {@code gwtRequest} endpoint and reports the response body to {@link
 * RfTransport.Callback}. The synchronous transport in the browser test module exists only because
 * TeaVM's JUnit tests execute on the browser main thread.
 *
 * <p>Timeouts, aborts and network errors reach the callback exactly once.
 */
public final class XhrRfTransport implements RfTransport {
  private final long timeoutMillis;
  private final boolean withCredentials;

  public XhrRfTransport() {
    this(0L, false);
  }

  public XhrRfTransport(long timeoutMillis) {
    this(timeoutMillis, false);
  }

  public XhrRfTransport(long timeoutMillis, boolean withCredentials) {
    if (timeoutMillis < 0) {
      throw new IllegalArgumentException("timeoutMillis must not be negative");
    }
    this.timeoutMillis = timeoutMillis;
    this.withCredentials = withCredentials;
  }

  @Override
  public void send(String url, String payload, Callback callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    boolean[] settled = {false};
    try {
      xhr.open("POST", url, true);
      xhr.withCredentials = withCredentials;
      if (timeoutMillis > 0) {
        xhr.timeout = (int) Math.min(Integer.MAX_VALUE, timeoutMillis);
      }
      xhr.setRequestHeader("Content-Type", "application/json; charset=utf-8");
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
                  new IllegalStateException(
                      "RequestFactory HTTP " + xhr.status + " " + xhr.statusText + " from " + url));
            }
          };
      xhr.onerror =
          event -> {
            failOnce(settled, callback, "Network error calling " + url);
            return null;
          };
      xhr.onabort =
          event -> failOnce(settled, callback, "RequestFactory request aborted for " + url);
      xhr.ontimeout =
          event ->
              failOnce(
                  settled,
                  callback,
                  "RequestFactory request timed out after " + timeoutMillis + " ms calling " + url);
      xhr.send(payload);
    } catch (RuntimeException e) {
      failOnce(settled, callback, "Could not send RequestFactory request to " + url, e);
    }
  }

  private static void failOnce(boolean[] settled, Callback callback, String message) {
    failOnce(settled, callback, message, null);
  }

  private static void failOnce(
      boolean[] settled, Callback callback, String message, Throwable cause) {
    if (settled[0]) {
      return;
    }
    settled[0] = true;
    callback.onFailure(
        cause == null
            ? new IllegalStateException(message)
            : new IllegalStateException(message, cause));
  }
}
