package com.google.web.bindery.requestfactory.shared;

public interface RequestContext {
  <T extends RequestContext> T append(T other);

  <T extends BaseProxy> T create(Class<T> clazz);

  <T extends BaseProxy> T edit(T object);

  <P extends EntityProxy> Request<P> find(EntityProxyId<P> proxyId);

  void fire();

  void fire(Receiver<Void> receiver);

  RequestFactory getRequestFactory();

  boolean isChanged();
}
