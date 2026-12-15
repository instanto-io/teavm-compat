package io.instanto.requestfactory.runtime;

import java.util.Map;

/**
 * A generated proxy implementation's runtime view. The codec uses this to read and write property
 * maps without reflection.
 */
public interface RfProxy {

  String typeToken();

  /** The public proxy interface implemented by this generated class. */
  Class<?> proxyClass();

  boolean entity();

  String serverId();

  void serverId(String serverId);

  String version();

  void version(String version);

  Integer clientId();

  void clientId(Integer clientId);

  Integer syntheticId();

  void syntheticId(Integer syntheticId);

  /** True when a property was assigned since the proxy was created or edited. */
  boolean dirty();

  void dirty(boolean dirty);

  Map<String, Object> writeProperties(RfCodec codec);

  /** Only properties assigned since the proxy was created or edited. */
  Map<String, Object> writeDelta(RfCodec codec);

  void readProperties(Map<String, Object> properties, RfCodec codec, RfCodec.Decoded decoded);

  /** Directly referenced proxies, used to collect nested write operations. */
  java.util.List<RfProxy> referencedProxies();

  RfProxy copy();
}
