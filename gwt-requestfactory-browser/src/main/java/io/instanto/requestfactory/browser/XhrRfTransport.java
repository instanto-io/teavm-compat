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
 */
public final class XhrRfTransport implements RfTransport {

  @Override
  public void send(String url, String payload, Callback callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    try {
      xhr.open("POST", url, true);
      xhr.setRequestHeader("Content-Type", "application/json; charset=utf-8");
      xhr.onload =
          event -> {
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
            callback.onFailure(new IllegalStateException("Network error calling " + url));
            return null;
          };
      xhr.send(payload);
    } catch (RuntimeException e) {
      callback.onFailure(
          new IllegalStateException("Could not send RequestFactory request to " + url, e));
    }
  }
}
