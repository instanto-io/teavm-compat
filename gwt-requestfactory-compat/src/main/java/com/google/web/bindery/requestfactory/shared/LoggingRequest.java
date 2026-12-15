package com.google.web.bindery.requestfactory.shared;

/** Client-side access to the stock server logging service. */
@ServiceName("com.google.web.bindery.requestfactory.server.Logging")
public interface LoggingRequest extends RequestContext {

  Request<Void> logMessage(String serializedLogRecordString);
}
