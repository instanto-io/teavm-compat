package io.instanto.gwtrpc.browser;

import elemental2.dom.XMLHttpRequest;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcTransportException;
import io.instanto.gwtrpc.discovery.GwtRpcDeploymentDiscovery;

/** Fetches a text resource with asynchronous XHR. */
public final class XhrTextFetcher implements GwtRpcDeploymentDiscovery.TextFetcher {

  @Override
  public void get(String url, RpcCallback<String> callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    try {
      xhr.open("GET", url, true);
      xhr.onload =
          event -> {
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
            callback.onFailure(new RpcTransportException("Network error fetching " + url));
            return null;
          };
      xhr.send();
    } catch (RuntimeException e) {
      callback.onFailure(new RpcTransportException("Could not fetch " + url, e));
    }
  }
}
