package com.google.web.bindery.requestfactory.shared;

@Deprecated
public interface Violation {
  BaseProxy getInvalidProxy();

  String getMessage();

  BaseProxy getOriginalProxy();

  String getPath();

  EntityProxyId<?> getProxyId();
}
