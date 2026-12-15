package io.instanto.gwtrpc;

/**
 * Callback-based transport used by browser and worker clients. The callback must be invoked exactly
 * once.
 */
public interface AsyncRpcTransport {

  void post(RpcHttpRequest request, Callback callback);

  /**
   * Adapts a blocking transport, for JVM tests, workers or a synchronous in-process harness. The
   * callback runs on the calling thread.
   */
  static AsyncRpcTransport from(RpcTransport transport) {
    return (request, callback) -> {
      try {
        callback.onSuccess(transport.post(request));
      } catch (Throwable failure) {
        callback.onFailure(failure);
      }
    };
  }

  interface Callback {
    void onSuccess(String responseBody);

    void onFailure(Throwable failure);
  }
}
