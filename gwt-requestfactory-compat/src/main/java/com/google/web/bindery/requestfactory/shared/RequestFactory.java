package com.google.web.bindery.requestfactory.shared;

import com.google.web.bindery.event.shared.EventBus;

public interface RequestFactory {
  String JSON_CONTENT_TYPE_UTF8 = "application/json; charset=utf-8";

  <P extends EntityProxy> Request<P> find(EntityProxyId<P> proxyId);

  EventBus getEventBus();

  String getHistoryToken(Class<? extends EntityProxy> clazz);

  String getHistoryToken(EntityProxyId<?> proxy);

  Class<? extends EntityProxy> getProxyClass(String historyToken);

  <T extends EntityProxy> EntityProxyId<T> getProxyId(String historyToken);

  RequestTransport getRequestTransport();

  ProxySerializer getSerializer(ProxyStore store);

  void initialize(EventBus eventBus);

  void initialize(EventBus eventBus, RequestTransport transport);
}
