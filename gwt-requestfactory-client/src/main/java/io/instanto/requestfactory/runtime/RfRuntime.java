package io.instanto.requestfactory.runtime;

import io.instanto.requestfactory.client.RfClient;

/** Per-factory runtime state: client, proxy registry, codec and client-id sequence. */
public final class RfRuntime {

  private RfClient client;
  private final RfProxyRegistry registry = new RfProxyRegistry();
  private final RfCodec codec = new RfCodec(registry);
  private int nextClientId = 1;

  public RfRuntime(RfClient client) {
    this.client = client;
  }

  public RfClient client() {
    return client;
  }

  public void client(RfClient client) {
    this.client = client;
  }

  public RfProxyRegistry registry() {
    return registry;
  }

  public RfCodec codec() {
    return codec;
  }

  public int nextClientId() {
    return nextClientId++;
  }
}
