package io.instanto.requestfactory.client;

public final class RfClient {

  public static final String CONTENT_TYPE = "application/json; charset=utf-8";

  private final String requestUrl;
  private final String factoryToken;
  private final RfTransport transport;

  public RfClient(String requestUrl, String factoryToken, RfTransport transport) {
    this.requestUrl = requestUrl;
    this.factoryToken = factoryToken;
    this.transport = transport;
  }

  public String requestUrl() {
    return requestUrl;
  }

  public String factoryToken() {
    return factoryToken;
  }

  public RfRequest newRequest() {
    return new RfRequest(factoryToken);
  }

  public void fire(RfRequest request, Callback callback) {
    transport.send(
        requestUrl,
        request.toJson(),
        new RfTransport.Callback() {
          @Override
          public void onSuccess(String payload) {
            RfResponse response;
            try {
              response = RfResponse.parse(payload);
            } catch (RuntimeException e) {
              callback.onFailure(e);
              return;
            }
            callback.onSuccess(response);
          }

          @Override
          public void onFailure(Throwable failure) {
            callback.onFailure(failure);
          }
        });
  }

  @FunctionalInterface
  public interface Callback {
    void onSuccess(RfResponse response);

    default void onFailure(Throwable failure) {}
  }
}
