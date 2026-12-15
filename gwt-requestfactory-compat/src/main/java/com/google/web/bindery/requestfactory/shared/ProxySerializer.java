package com.google.web.bindery.requestfactory.shared;

public interface ProxySerializer {
  <T extends BaseProxy> T deserialize(Class<T> proxyType, String key);

  <T extends EntityProxy> T deserialize(EntityProxyId<T> id);

  String serialize(BaseProxy proxy);
}
