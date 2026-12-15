package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;

/** Generated proxy stable id. */
public final class RfProxyId<P extends EntityProxy> implements EntityProxyId<P> {

  private final Class<P> proxyClass;
  private final String typeToken;
  private final String serverId;
  private final Integer clientId;
  private final String version;

  public RfProxyId(
      Class<P> proxyClass, String typeToken, String serverId, Integer clientId, String version) {
    this.proxyClass = proxyClass;
    this.typeToken = typeToken;
    this.serverId = serverId;
    this.clientId = clientId;
    this.version = version;
  }

  @Override
  public Class<P> getProxyClass() {
    return proxyClass;
  }

  public String typeToken() {
    return typeToken;
  }

  public String serverId() {
    return serverId;
  }

  public Integer clientId() {
    return clientId;
  }

  public String version() {
    return version;
  }

  public boolean isEphemeral() {
    return serverId == null;
  }

  @Override
  public String toString() {
    String type = proxyClass.getName();
    if (serverId != null) {
      return serverId + "@0@" + type;
    }
    return clientId + "@1@" + type;
  }
}
