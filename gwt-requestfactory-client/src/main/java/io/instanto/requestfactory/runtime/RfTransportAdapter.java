package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.RequestTransport;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import io.instanto.requestfactory.client.RfTransport;

/** Adapts GWT's RequestTransport to the runtime's payload transport. */
public final class RfTransportAdapter implements RfTransport {

  private final RequestTransport delegate;

  public RfTransportAdapter(RequestTransport delegate) {
    this.delegate = delegate;
  }

  @Override
  public void send(String url, String payload, Callback callback) {
    delegate.send(
        payload,
        new RequestTransport.TransportReceiver() {
          @Override
          public void onTransportSuccess(String responsePayload) {
            callback.onSuccess(responsePayload);
          }

          @Override
          public void onTransportFailure(ServerFailure failure) {
            callback.onFailure(new IllegalStateException(failure.getMessage()));
          }
        });
  }
}
