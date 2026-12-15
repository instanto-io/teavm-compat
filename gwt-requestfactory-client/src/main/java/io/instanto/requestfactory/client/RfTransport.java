package io.instanto.requestfactory.client;

/** Sends a RequestFactory payload and returns the response payload. */
public interface RfTransport {

  void send(String url, String payload, Callback callback);

  interface Callback {
    void onSuccess(String payload);

    void onFailure(Throwable failure);
  }
}
