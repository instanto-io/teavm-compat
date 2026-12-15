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
 */
public final class XhrRpcTransport implements AsyncRpcTransport {

  @Override
  public void post(RpcHttpRequest request, Callback callback) {
    XMLHttpRequest xhr = new XMLHttpRequest();
    try {
      xhr.open("POST", request.url(), true);
      xhr.setRequestHeader("Content-Type", "text/x-gwt-rpc; charset=UTF-8");
      for (Map.Entry<String, String> header : request.headers().entrySet()) {
        xhr.setRequestHeader(header.getKey(), header.getValue());
      }
      xhr.onload =
          event -> {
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
            callback.onFailure(new RpcTransportException("Network error calling " + request.url()));
            return null;
          };
      xhr.send(request.body());
    } catch (RuntimeException e) {
      callback.onFailure(
          new RpcTransportException("Could not send GWT-RPC request to " + request.url(), e));
    }
  }
}
