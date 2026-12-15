package com.google.gwt.http.client;

/** Thrown when a request cannot be initiated. */
public class RequestException extends Exception {

  public RequestException() {}

  public RequestException(String message) {
    super(message);
  }

  public RequestException(String message, Throwable cause) {
    super(message, cause);
  }
}
