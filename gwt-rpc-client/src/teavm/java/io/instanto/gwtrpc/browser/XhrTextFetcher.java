package io.instanto.gwtrpc.browser;

import elemental2.dom.XMLHttpRequest;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcTransportException;
import io.instanto.gwtrpc.discovery.GwtRpcDeploymentDiscovery;

/**
 * Fetches a text resource with asynchronous XHR. Timeouts, aborts and network errors are reported
 * through the callback exactly once.
 */
public final class XhrTextFetcher implements GwtRpcDeploymentDiscovery.TextFetcher {
  private final long timeoutMillis;
  private final boolean withCredentials;

  public XhrTextFetcher() {
    this(0L, false);
  }

  public XhrTextFetcher(long timeoutMillis) {
    this(timeoutMillis, false);
  }

  public XhrTextFetcher(long timeoutMillis, boolean withCredentials) {
    if (timeoutMillis < 0) {
      throw new IllegalArgumentException("timeoutMillis must not be negative");
    }
    this.timeoutMillis = timeoutMillis;
    this.withCredentials = withCredentials;
  }

  @Override
  public void get(String url, RpcCallback<String> callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    boolean[] settled = {false};
    try {
      xhr.open("GET", url, true);
      xhr.withCredentials = withCredentials;
      if (timeoutMillis > 0) {
        xhr.timeout = (int) Math.min(Integer.MAX_VALUE, timeoutMillis);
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
                      "HTTP " + xhr.status + " " + xhr.statusText + " fetching " + url));
            }
          };
      xhr.onerror =
          event -> {
            failOnce(settled, callback, new RpcTransportException("Network error fetching " + url));
            return null;
          };
      xhr.onabort =
          event ->
              failOnce(
                  settled, callback, new RpcTransportException("Request aborted fetching " + url));
      xhr.ontimeout =
          event ->
              failOnce(
                  settled,
                  callback,
                  new RpcTransportException(
                      "Request timed out after " + timeoutMillis + " ms fetching " + url));
      xhr.send();
    } catch (RuntimeException e) {
      failOnce(settled, callback, new RpcTransportException("Could not fetch " + url, e));
    }
  }

  private static void failOnce(boolean[] settled, RpcCallback<String> callback, Throwable failure) {
    if (settled[0]) {
      return;
    }
    settled[0] = true;
    callback.onFailure(failure);
  }
}
