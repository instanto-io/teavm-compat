package com.google.web.bindery.requestfactory.shared;

public abstract class Locator<T, I> {
  public abstract T create(Class<? extends T> clazz);

  public abstract T find(Class<? extends T> clazz, I id);

  public abstract Class<T> getDomainType();

  public abstract I getId(T domainObject);

  public abstract Class<I> getIdType();

  public abstract Object getVersion(T domainObject);

  public boolean isLive(T domainObject) {
    @SuppressWarnings("unchecked")
    Class<T> clazz = (Class<T>) domainObject.getClass();
    return find(clazz, getId(domainObject)) != null;
  }
}
