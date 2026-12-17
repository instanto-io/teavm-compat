package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import io.instanto.requestfactory.client.RfResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entity/value proxy codec for the RequestFactory standard dialect.
 *
 * <p>It works only with generated {@link RfProxy} implementations, never with reflection.
 */
public final class RfCodec {

  private final RfProxyRegistry registry;

  public RfCodec(RfProxyRegistry registry) {
    this.registry = registry;
  }

  public RfProxyRegistry registry() {
    return registry;
  }

  public static final class Decoded {
    private final Map<String, RfProxy> byKey = new LinkedHashMap<>();

    RfProxy get(String token, String serverId, Integer clientId, Integer syntheticId) {
      return byKey.get(key(token, serverId, clientId, syntheticId));
    }

    void put(String token, String serverId, Integer clientId, Integer syntheticId, RfProxy proxy) {
      byKey.put(key(token, serverId, clientId, syntheticId), proxy);
    }
  }

  public Decoded decodeOperations(RfResponse response) {
    return decodeOperations(response.operations());
  }

  public Decoded decodeOperations(List<?> operations) {
    Decoded decoded = new Decoded();
    for (Object value : operations) {
      if (!(value instanceof Map)) {
        continue;
      }
      @SuppressWarnings("unchecked")
      Map<String, Object> operation = (Map<String, Object>) value;
      String token = string(operation.get("T"));
      if (token == null) {
        continue;
      }
      RfProxyFactory factory = registry.forToken(token);
      if (factory == null) {
        continue;
      }
      String serverId = string(operation.get("S"));
      Integer clientId = integer(operation.get("C"));
      Integer syntheticId = integer(operation.get("Y"));
      RfProxy proxy = decoded.get(token, serverId, clientId, syntheticId);
      if (proxy == null) {
        proxy = factory.create();
        decoded.put(token, serverId, clientId, syntheticId, proxy);
      }
      proxy.serverId(serverId);
      proxy.clientId(clientId);
      proxy.syntheticId(syntheticId);
      String version = string(operation.get("V"));
      if (version != null) {
        proxy.version(version);
      }
      Object properties = operation.get("P");
      if (properties instanceof Map) {
        proxy.readProperties(castMap(properties), this, decoded);
      }
    }
    return decoded;
  }

  public Object decodeResult(RfResponse response, Decoded decoded) {
    return decodeValue(response.result(0), null, decoded);
  }

  public Object decodeValue(Object raw, Decoded decoded) {
    return decodeValue(raw, null, decoded);
  }

  @SuppressWarnings("unchecked")
  public Object decodeValue(Object raw, RfProxyFactory factory, Decoded decoded) {
    if (raw == null) {
      return null;
    }
    if (raw instanceof List) {
      List<Object> values = new ArrayList<>();
      for (Object item : (List<?>) raw) {
        values.add(decodeValue(item, factory, decoded));
      }
      return values;
    }
    if (raw instanceof Map) {
      Map<String, Object> map = (Map<String, Object>) raw;
      if (map.get("T") != null) {
        return decodeReference(map, decoded);
      }
      if (factory != null) {
        RfProxy proxy = factory.create();
        proxy.readProperties(map, this, decoded);
        return proxy;
      }
      Map<String, Object> values = new LinkedHashMap<>();
      for (Map.Entry<String, Object> entry : map.entrySet()) {
        values.put(entry.getKey(), decodeValue(entry.getValue(), null, decoded));
      }
      return values;
    }
    return raw;
  }

  @SuppressWarnings("unchecked")
  public RfProxy decodeReference(Object raw, Decoded decoded) {
    if (!(raw instanceof Map)) {
      return null;
    }
    Map<String, Object> reference = (Map<String, Object>) raw;
    String token = string(reference.get("T"));
    if (token == null) {
      throw new IllegalStateException(
          "RequestFactory proxy reference has no type token: " + reference);
    }
    String serverId = string(reference.get("S"));
    Integer clientId = integer(reference.get("C"));
    Integer syntheticId = integer(reference.get("Y"));
    RfProxy proxy = decoded.get(token, serverId, clientId, syntheticId);
    if (proxy != null) {
      return proxy;
    }
    RfProxyFactory factory = registry.forToken(token);
    if (factory == null) {
      throw new IllegalStateException(
          "No proxy factory registered for RequestFactory type token '" + token + "'");
    }
    proxy = factory.create();
    proxy.serverId(serverId);
    proxy.clientId(clientId);
    proxy.syntheticId(syntheticId);
    decoded.put(token, serverId, clientId, syntheticId, proxy);
    return proxy;
  }

  public Map<String, Object> encodeId(RfProxy proxy) {
    Map<String, Object> reference = new LinkedHashMap<>();
    reference.put("T", proxy.typeToken());
    if (proxy.serverId() != null) {
      reference.put("S", proxy.serverId());
    } else if (proxy.syntheticId() != null) {
      reference.put("R", "2");
      reference.put("Y", proxy.syntheticId());
    } else {
      reference.put("R", "1");
      reference.put("C", proxy.clientId());
    }
    return reference;
  }

  public Map<String, Object> encodeId(EntityProxyId<?> id) {
    if (!(id instanceof RfProxyId)) {
      throw new IllegalArgumentException("Unsupported proxy id " + id);
    }
    RfProxyId<?> proxyId = (RfProxyId<?>) id;
    Map<String, Object> reference = new LinkedHashMap<>();
    reference.put("T", proxyId.typeToken());
    if (proxyId.serverId() != null) {
      reference.put("S", proxyId.serverId());
    } else {
      reference.put("R", "1");
      reference.put("C", proxyId.clientId());
    }
    return reference;
  }

  public Map<String, Object> encodeOperation(RfProxy proxy, String writeOperation) {
    return encodeOperation(proxy, writeOperation, "UPDATE".equals(writeOperation));
  }

  /** Always writes the full property map, used for proxy serialization. */
  public Map<String, Object> encodeFullOperation(RfProxy proxy, String writeOperation) {
    return encodeOperation(proxy, writeOperation, false);
  }

  private Map<String, Object> encodeOperation(RfProxy proxy, String writeOperation, boolean delta) {
    Map<String, Object> operation = new LinkedHashMap<>();
    operation.put("T", proxy.typeToken());
    if (proxy.serverId() != null) {
      operation.put("S", proxy.serverId());
    } else if (proxy.syntheticId() != null) {
      operation.put("R", "2");
      operation.put("Y", proxy.syntheticId());
    } else {
      operation.put("R", "1");
      operation.put("C", proxy.clientId());
    }
    if (proxy.version() != null) {
      operation.put("V", proxy.version());
    }
    operation.put("O", writeOperation);
    operation.put("P", delta ? proxy.writeDelta(this) : proxy.writeProperties(this));
    return operation;
  }

  /** Collects the root and every reachable proxy with full properties. */
  public List<Map<String, Object>> encodeFullGraph(RfProxy root) {
    List<Map<String, Object>> operations = new ArrayList<>();
    collectFullGraph(root, operations, new ArrayList<>());
    return operations;
  }

  private void collectFullGraph(
      RfProxy proxy, List<Map<String, Object>> operations, List<RfProxy> visited) {
    if (proxy == null) {
      return;
    }
    for (RfProxy seen : visited) {
      if (seen == proxy) {
        return;
      }
    }
    visited.add(proxy);
    operations.add(encodeFullOperation(proxy, proxy.serverId() == null ? "PERSIST" : "UPDATE"));
    for (RfProxy child : proxy.referencedProxies()) {
      collectFullGraph(child, operations, visited);
    }
  }

  /** Collects the root operation and every dirty nested proxy operation. */
  public List<Map<String, Object>> encodeOperations(RfProxy root, String writeOperation) {
    return encodeOperations(root, writeOperation, new ArrayList<>());
  }

  /**
   * Collects operations while sharing the visited list with the caller, so a proxy reached through
   * several request parameters is written only once.
   */
  public List<Map<String, Object>> encodeOperations(
      RfProxy root, String writeOperation, List<RfProxy> visited) {
    List<Map<String, Object>> operations = new ArrayList<>();
    collectOperations(root, writeOperation, operations, visited, true);
    return operations;
  }

  private void collectOperations(
      RfProxy proxy,
      String writeOperation,
      List<Map<String, Object>> operations,
      List<RfProxy> visited,
      boolean root) {
    if (proxy == null) {
      return;
    }
    for (RfProxy seen : visited) {
      if (seen == proxy) {
        return;
      }
    }
    visited.add(proxy);

    boolean isNew = proxy.serverId() == null;
    if (root || isNew || proxy.dirty()) {
      operations.add(encodeOperation(proxy, isNew ? "PERSIST" : writeOperation));
    }
    for (RfProxy child : proxy.referencedProxies()) {
      collectOperations(child, "UPDATE", operations, visited, false);
    }
  }

  @SuppressWarnings("unchecked")
  public Object encodeValue(Object value) {
    if (value == null) {
      return null;
    }
    if (value instanceof RfProxy) {
      return encodeId((RfProxy) value);
    }
    if (value instanceof Enum<?>) {
      return ((Enum<?>) value).ordinal();
    }
    if (value instanceof java.util.Date) {
      return java.lang.String.valueOf(((java.util.Date) value).getTime());
    }
    if (value instanceof Long) {
      return java.lang.String.valueOf(value);
    }
    if (value instanceof EntityProxyId) {
      return encodeId((EntityProxyId<?>) value);
    }
    if (value instanceof Iterable) {
      List<Object> values = new ArrayList<>();
      for (Object item : (Iterable<Object>) value) {
        values.add(encodeValue(item));
      }
      return values;
    }
    if (value instanceof Map) {
      Map<String, Object> encoded = new LinkedHashMap<>();
      for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
        encoded.put(String.valueOf(entry.getKey()), encodeValue(entry.getValue()));
      }
      return encoded;
    }
    return value;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> castMap(Object value) {
    return (Map<String, Object>) value;
  }

  private static String key(String token, String serverId, Integer clientId, Integer syntheticId) {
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
    return Integer.parseInt(value.toString());
  }
}
