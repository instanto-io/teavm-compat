package com.google.gwt.http.client;

/** A request initiated by {@link RequestBuilder}. */
public class Request {

  private final elemental2.dom.XMLHttpRequest xhr;

  Request(elemental2.dom.XMLHttpRequest xhr) {
    this.xhr = xhr;
  }

  public void cancel() {
    xhr.abort();
  }

  public boolean isPending() {
    return xhr.readyState > 0 && xhr.readyState < 4;
  }
}
