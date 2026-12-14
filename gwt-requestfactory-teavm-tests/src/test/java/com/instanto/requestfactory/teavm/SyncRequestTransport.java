package com.instanto.requestfactory.teavm;

import com.google.web.bindery.requestfactory.shared.RequestTransport;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import io.instanto.requestfactory.client.RfTransport;

/** Synchronous RequestTransport for TeaVM browser tests. */
public final class SyncRequestTransport implements RequestTransport {

  private final String url;
  private final SyncXhrTransport delegate = new SyncXhrTransport();

  public SyncRequestTransport(String url) {
    this.url = url;
  }

  @Override
  public void send(String payload, TransportReceiver receiver) {
    delegate.send(
        url,
        payload,
        new RfTransport.Callback() {
          @Override
          public void onSuccess(String responsePayload) {
            receiver.onTransportSuccess(responsePayload);
          }

          @Override
          public void onFailure(Throwable failure) {
            receiver.onTransportFailure(
                new ServerFailure(
                    failure.getMessage() == null ? failure.toString() : failure.getMessage()));
          }
        });
  }
}
