package com.google.web.bindery.requestfactory.shared;

public class ServerFailure {
  private final String message;
  private final String stackTraceString;
  private final String exceptionType;
  private final boolean fatal;
  private RequestContext requestContext;

  public ServerFailure() {
    this(null);
  }

  public ServerFailure(String message) {
    this(message, null, null, true);
  }

  public ServerFailure(
      String message, String exceptionType, String stackTraceString, boolean fatal) {
    this.message = message;
    this.exceptionType = exceptionType;
    this.stackTraceString = stackTraceString;
    this.fatal = fatal;
  }

  public String getExceptionType() {
    return exceptionType;
  }

  public String getMessage() {
    return message;
  }

  public RequestContext getRequestContext() {
    return requestContext;
  }

  public String getStackTraceString() {
    return stackTraceString;
  }

  public boolean isFatal() {
    return fatal;
  }

  public void setRequestContext(RequestContext requestContext) {
    this.requestContext = requestContext;
  }
}
