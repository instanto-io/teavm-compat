package com.google.web.bindery.requestfactory.shared;

public interface Request<T> {
  void fire();

  void fire(Receiver<? super T> receiver);

  RequestContext getRequestContext();

  RequestContext to(Receiver<? super T> receiver);

  Request<T> with(String... propertyRefs);
}
