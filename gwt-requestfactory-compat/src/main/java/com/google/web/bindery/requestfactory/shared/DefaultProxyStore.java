package com.google.web.bindery.requestfactory.shared;

import com.google.web.bindery.autobean.shared.Splittable;
import io.instanto.wire.json.Json;
import io.instanto.wire.runtime.JsonSplittable;
import java.util.LinkedHashMap;
import java.util.Map;

/** In-memory {@link ProxyStore} that can be encoded to and from JSON. */
public class DefaultProxyStore implements ProxyStore {

  private static final String NEXT_ID = "__nextId";

  private final Map<String, Splittable> values = new LinkedHashMap<>();
  private int nextId;

  public DefaultProxyStore() {}

  public DefaultProxyStore(String payload) {
    Map<String, Object> parsed = Json.parseObject(payload);
    Object next = parsed.remove(NEXT_ID);
    if (next instanceof Number) {
      nextId = ((Number) next).intValue();
    }
    for (Map.Entry<String, Object> entry : parsed.entrySet()) {
      values.put(entry.getKey(), new JsonSplittable(entry.getValue()));
    }
  }

  public String encode() {
    Map<String, Object> encoded = new LinkedHashMap<>();
    for (Map.Entry<String, Splittable> entry : values.entrySet()) {
      encoded.put(entry.getKey(), Json.parse(entry.getValue().getPayload()));
    }
    encoded.put(NEXT_ID, nextId);
    return Json.stringify(encoded);
  }

  @Override
  public Splittable get(String key) {
    return values.get(key);
  }

  @Override
  public int nextId() {
    return nextId++;
  }

  @Override
  public void put(String key, Splittable value) {
    values.put(key, value);
  }
}
