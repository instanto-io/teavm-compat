package com.google.gwt.http.client;

/** Callback for {@link RequestBuilder#send()}. */
public interface RequestCallback {

  void onError(Request request, Throwable exception);

  void onResponseReceived(Request request, Response response);
}
