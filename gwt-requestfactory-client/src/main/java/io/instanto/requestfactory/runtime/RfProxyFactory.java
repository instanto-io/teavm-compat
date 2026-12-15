package io.instanto.requestfactory.runtime;

/** Creates proxy instances without reflection. */
public interface RfProxyFactory {

  String typeToken();

  Class<?> proxyClass();

  boolean entity();

  RfProxy create();
}
