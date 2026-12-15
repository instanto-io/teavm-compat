package com.google.web.bindery.requestfactory.shared;

public interface ServiceLocator {
  Object getInstance(Class<?> clazz);
}
