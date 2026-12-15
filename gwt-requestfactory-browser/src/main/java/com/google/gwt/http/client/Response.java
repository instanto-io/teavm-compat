package com.google.gwt.http.client;

/** HTTP response passed to {@link RequestCallback}. */
public class Response {

  public static final int SC_OK = 200;

  private final elemental2.dom.XMLHttpRequest xhr;

  Response(elemental2.dom.XMLHttpRequest xhr) {
    this.xhr = xhr;
  }

  public int getStatusCode() {
    return xhr.status;
  }

  public String getStatusText() {
    return xhr.statusText;
  }

  public String getText() {
    return xhr.responseText;
  }

  public String getHeader(String header) {
    return xhr.getResponseHeader(header);
  }

  public String getHeaders() {
    return xhr.getAllResponseHeaders();
  }
}
