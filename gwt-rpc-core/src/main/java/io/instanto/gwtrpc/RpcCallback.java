package io.instanto.gwtrpc;

/** Receives the outcome of an asynchronous GWT-RPC call. */
public interface RpcCallback<T> {

  void onSuccess(T value);

  void onFailure(Throwable failure);
}
