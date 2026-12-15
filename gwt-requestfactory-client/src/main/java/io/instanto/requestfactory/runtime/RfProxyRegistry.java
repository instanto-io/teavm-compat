package io.instanto.requestfactory.runtime;

import java.util.LinkedHashMap;
import java.util.Map;

/** Registry of generated proxy factories, keyed by type token and proxy class. */
public final class RfProxyRegistry {

  private final Map<String, RfProxyFactory> byToken = new LinkedHashMap<>();
  private final Map<String, RfProxyFactory> byClass = new LinkedHashMap<>();

  public void register(RfProxyFactory factory) {
    byToken.put(factory.typeToken(), factory);
    byClass.put(factory.proxyClass().getName(), factory);
  }

  public RfProxyFactory forToken(String typeToken) {
    return byToken.get(typeToken);
  }

  public RfProxyFactory forClass(Class<?> proxyClass) {
    return byClass.get(proxyClass.getName());
  }

  public RfProxyFactory forClassName(String proxyClassName) {
    return byClass.get(proxyClassName);
  }

  public boolean isEmpty() {
    return byToken.isEmpty();
  }
}
