package com.google.web.bindery.requestfactory.shared;

public interface InstanceRequest<P extends BaseProxy, T> {
  Request<T> using(P instanceObject);
}
