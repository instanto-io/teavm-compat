package io.instanto.requestfactory.runtime;

import com.google.web.bindery.autobean.shared.Splittable;
import com.google.web.bindery.requestfactory.shared.BaseProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.ProxySerializer;
import com.google.web.bindery.requestfactory.shared.ProxyStore;
import io.instanto.wire.json.Json;
import io.instanto.wire.runtime.JsonSplittable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Serializes generated proxy graphs into a {@link ProxyStore}. */
public final class RfProxySerializer implements ProxySerializer {

  private final RfRuntime runtime;
  private final ProxyStore store;
  private final Map<String, String> idToKey = new LinkedHashMap<>();

  public RfProxySerializer(RfRuntime runtime, ProxyStore store) {
    this.runtime = runtime;
    this.store = store;
  }

  @Override
  public String serialize(BaseProxy proxy) {
    if (!(proxy instanceof RfProxy)) {
      throw new IllegalArgumentException("Not a generated proxy: " + proxy);
    }
    RfProxy generated = (RfProxy) proxy;
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("O", runtime.codec().encodeFullGraph(generated));
    String key = Integer.toString(store.nextId());
    store.put(key, new JsonSplittable(Json.parse(Json.stringify(state))));
    if (generated.entity()) {
      idToKey.put(
          idKey(
              generated.typeToken(),
              generated.serverId(),
              generated.clientId(),
              generated.syntheticId()),
          key);
    }
    return key;
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends BaseProxy> T deserialize(Class<T> proxyType, String key) {
    Splittable state = store.get(key);
    if (state == null || state == Splittable.NULL || state.isUndefined("O")) {
      return null;
    }
    Object parsed = Json.parse(state.get("O").getPayload());
    if (!(parsed instanceof List<?>)) {
      return null;
    }
    List<?> operations = (List<?>) parsed;
    RfCodec.Decoded decoded = runtime.codec().decodeOperations(operations);
    Object first = operations.isEmpty() ? null : operations.get(0);
    if (!(first instanceof Map<?, ?>)) {
      return null;
    }
    Map<?, ?> root = (Map<?, ?>) first;
    RfProxy proxy =
        decoded.get(
            string(root.get("T")),
            string(root.get("S")),
            integer(root.get("C")),
            integer(root.get("Y")));
    if (proxy == null) {
      return null;
    }
    return proxyType.cast(proxy);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends EntityProxy> T deserialize(EntityProxyId<T> id) {
    if (!(id instanceof RfProxyId)) {
      throw new IllegalArgumentException("Unsupported proxy id " + id);
    }
    RfProxyId<T> proxyId = (RfProxyId<T>) id;
    String key =
        idToKey.get(idKey(proxyId.typeToken(), proxyId.serverId(), proxyId.clientId(), null));
    if (key != null && store.get(key) != null) {
      return deserialize((Class<T>) proxyId.getProxyClass(), key);
    }
    RfProxyFactory factory = runtime.registry().forToken(proxyId.typeToken());
    if (factory == null) {
      return null;
    }
    RfProxy proxy = factory.create();
    proxy.serverId(proxyId.serverId());
    proxy.clientId(proxyId.clientId());
    proxy.version(proxyId.version());
    return (T) proxy;
  }

  private static String idKey(
      String token, String serverId, Integer clientId, Integer syntheticId) {
    if (serverId != null) {
      return token + "|S:" + serverId;
    }
    if (syntheticId != null) {
      return token + "|Y:" + syntheticId;
    }
    return token + "|C:" + clientId;
  }

  private static String string(Object value) {
    return value == null ? null : value.toString();
  }

  private static Integer integer(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof Number) {
      return ((Number) value).intValue();
    }
    return Integer.valueOf(value.toString());
  }
}
