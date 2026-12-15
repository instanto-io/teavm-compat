package com.google.web.bindery.requestfactory.shared;

@ProxyFor(Object.class)
public interface EntityProxyId<P extends EntityProxy> {
  Class<P> getProxyClass();
}
