package io.instanto.gwtrpc;

import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/**
 * Non-blocking GWT-RPC client.
 *
 * <p>The request body is built synchronously; only the HTTP exchange is asynchronous. Generated
 * TeaVM/Verrai stubs use this form so a browser call never blocks the UI thread.
 */
public final class GwtRpcAsyncClient {

  private final GwtRpcEndpoint endpoint;
  private final AsyncRpcTransport transport;

  public GwtRpcAsyncClient(GwtRpcEndpoint endpoint, AsyncRpcTransport transport) {
    this.endpoint = endpoint;
    this.transport = transport;
  }

  public GwtRpcEndpoint endpoint() {
    return endpoint;
  }

  public SerializationStreamWriter newRequest() {
    return endpoint.newRequest();
  }

  public void invoke(
      String relativePath,
      SerializationStreamWriter request,
      RpcCallback<SerializationStreamReader> callback) {
    RpcHttpRequest httpRequest = endpoint.httpRequest(relativePath, request);
    try {
      transport.post(
          httpRequest,
          new AsyncRpcTransport.Callback() {
            @Override
            public void onSuccess(String responseBody) {
              SerializationStreamReader reader;
              try {
                reader = endpoint.decode(responseBody);
              } catch (Throwable failure) {
                callback.onFailure(failure);
                return;
              }
              callback.onSuccess(reader);
            }

            @Override
            public void onFailure(Throwable failure) {
              callback.onFailure(
                  new RpcTransportException(
                      "GWT-RPC call to " + httpRequest.url() + " failed", failure));
            }
          });
    } catch (RuntimeException e) {
      callback.onFailure(
          new RpcTransportException("GWT-RPC call to " + httpRequest.url() + " failed", e));
    }
  }
}
