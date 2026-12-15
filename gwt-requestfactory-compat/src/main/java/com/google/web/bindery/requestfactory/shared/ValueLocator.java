package com.google.web.bindery.requestfactory.shared;

public abstract class ValueLocator<T> extends Locator<T, Void> {
  @Override
  public final Class<T> getDomainType() {
    return null;
  }

  @Override
  public final Void getId(T domainObject) {
    return null;
  }

  @Override
  public final Class<Void> getIdType() {
    return null;
  }

  @Override
  public final Object getVersion(T domainObject) {
    return null;
  }
}
