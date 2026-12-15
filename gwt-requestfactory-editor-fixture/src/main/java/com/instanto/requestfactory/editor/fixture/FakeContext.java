package com.instanto.requestfactory.editor.fixture;

import com.google.web.bindery.requestfactory.shared.BaseProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.RequestFactory;

/** Minimal context used to test the generated editor driver without a server. */
public final class FakeContext implements RequestContext {

  @Override
  public <T extends RequestContext> T append(T other) {
    return other;
  }

  @Override
  public <T extends BaseProxy> T create(Class<T> clazz) {
    throw new UnsupportedOperationException();
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends BaseProxy> T edit(T object) {
    return object;
  }

  @Override
  public <P extends EntityProxy> Request<P> find(EntityProxyId<P> proxyId) {
    throw new UnsupportedOperationException();
  }

  @Override
  public void fire() {}

  @Override
  public void fire(Receiver<Void> receiver) {
    if (receiver != null) {
      receiver.onSuccess(null);
    }
  }

  @Override
  public RequestFactory getRequestFactory() {
    return null;
  }

  @Override
  public boolean isChanged() {
    return false;
  }
}
