package io.instanto.requestfactory.browser;

import com.google.web.bindery.requestfactory.shared.RequestTransport;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import io.instanto.requestfactory.client.RfTransport;

/**
 * Adapts {@link XhrRfTransport} to GWT's {@link RequestTransport} contract, so existing GWT call
 * sites can keep using {@code requests.initialize(eventBus, transport)}.
 */
public final class XhrRequestTransport implements RequestTransport {

  private final String url;
  private final XhrRfTransport delegate;

  public XhrRequestTransport(String url) {
    this(url, new XhrRfTransport());
  }

  public XhrRequestTransport(String url, long timeoutMillis, boolean withCredentials) {
    this(url, new XhrRfTransport(timeoutMillis, withCredentials));
  }

  public XhrRequestTransport(String url, XhrRfTransport delegate) {
    this.url = url;
    this.delegate = delegate;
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
