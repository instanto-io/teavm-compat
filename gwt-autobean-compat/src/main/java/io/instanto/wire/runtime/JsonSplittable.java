package io.instanto.wire.runtime;

import com.google.web.bindery.autobean.shared.Splittable;
import io.instanto.wire.json.Json;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A {@link Splittable} backed by the TeaVM-safe JSON tree. */
public final class JsonSplittable implements Splittable {

  private final Object value;
  private final String payload;
  private final Map<String, Object> reified = new LinkedHashMap<>();

  public JsonSplittable(Object value) {
    this(value, null);
  }

  private JsonSplittable(Object value, String payload) {
    this.value = value;
    this.payload = payload;
  }

  public static JsonSplittable parse(String payload) {
    Object value = Json.parse(payload);
    return new JsonSplittable(value, payload);
  }

  private static Splittable wrap(Object value) {
    return value == null ? Splittable.NULL : new JsonSplittable(value);
  }

  @Override
  public boolean asBoolean() {
    if (value instanceof Boolean) {
      return (Boolean) value;
    }
    if (value instanceof String) {
      return Boolean.parseBoolean((String) value);
    }
    if (value instanceof Number) {
      return ((Number) value).doubleValue() != 0;
    }
    return false;
  }

  @Override
  public double asNumber() {
    if (value instanceof Number) {
      return ((Number) value).doubleValue();
    }
    if (value instanceof String) {
      return Double.parseDouble((String) value);
    }
    if (value instanceof Boolean) {
      return (Boolean) value ? 1 : 0;
    }
    return 0;
  }

  @Override
  public void assign(Splittable parent, int index) {
    if (!(parent instanceof JsonSplittable)) {
      throw new IllegalArgumentException("Not a JSON splittable");
    }
    List<Object> list = ((JsonSplittable) parent).listValue();
    while (list.size() <= index) {
      list.add(null);
    }
    list.set(index, value);
  }

  @Override
  public void assign(Splittable parent, String propertyName) {
    if (!(parent instanceof JsonSplittable)) {
      throw new IllegalArgumentException("Not a JSON splittable");
    }
    ((JsonSplittable) parent).mapValue().put(propertyName, value);
  }

  @Override
  public String asString() {
    if (value == null) {
      return null;
    }
    if (value instanceof String) {
      return (String) value;
    }
    if (value instanceof Number || value instanceof Boolean) {
      return String.valueOf(value);
    }
    return value.toString();
  }

  @Override
  public Splittable deepCopy() {
    return parse(getPayload());
  }

  @Override
  public Splittable get(int index) {
    if (!(value instanceof List)) {
      return Splittable.NULL;
    }
    List<?> list = (List<?>) value;
    return index < 0 || index >= list.size() ? Splittable.NULL : wrap(list.get(index));
  }

  @Override
  public Splittable get(String key) {
    if (!(value instanceof Map)) {
      return Splittable.NULL;
    }
    Map<?, ?> map = (Map<?, ?>) value;
    return map.containsKey(key) ? wrap(map.get(key)) : Splittable.NULL;
  }

  @Override
  public String getPayload() {
    if (payload != null) {
      return payload;
    }
    return Json.stringify(value);
  }

  @Override
  public List<String> getPropertyKeys() {
    if (!(value instanceof Map)) {
      return Collections.emptyList();
    }
    List<String> keys = new ArrayList<>();
    for (Object key : ((Map<?, ?>) value).keySet()) {
      keys.add(String.valueOf(key));
    }
    return keys;
  }

  @Override
  public Object getReified(String key) {
    return reified.get(key);
  }

  @Override
  public boolean isBoolean() {
    return value instanceof Boolean;
  }

  @Override
  public boolean isIndexed() {
    return value instanceof List;
  }

  @Override
  public boolean isKeyed() {
    return value instanceof Map;
  }

  @Override
  public boolean isNull(int index) {
    if (!(value instanceof List)) {
      return true;
    }
    List<?> list = (List<?>) value;
    return index < 0 || index >= list.size() || list.get(index) == null;
  }

  @Override
  public boolean isNull(String key) {
    return !(value instanceof Map) || ((Map<?, ?>) value).get(key) == null;
  }

  @Override
  public boolean isNumber() {
    return value instanceof Number;
  }

  @Override
  public boolean isReified(String key) {
    return reified.containsKey(key);
  }

  @Override
  public boolean isString() {
    return value instanceof String;
  }

  @Override
  public boolean isUndefined(String key) {
    return !(value instanceof Map) || !((Map<?, ?>) value).containsKey(key);
  }

  @Override
  public void removeReified(String key) {
    reified.remove(key);
  }

  @Override
  public void setReified(String key, Object object) {
    reified.put(key, object);
  }

  @Override
  public void setSize(int i) {
    List<Object> list = listValue();
    while (list.size() > i) {
      list.remove(list.size() - 1);
    }
    while (list.size() < i) {
      list.add(null);
    }
  }

  @Override
  public int size() {
    if (value instanceof List) {
      return ((List<?>) value).size();
    }
    if (value instanceof Map) {
      return ((Map<?, ?>) value).size();
    }
    return 0;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> mapValue() {
    if (!(value instanceof Map)) {
      throw new IllegalStateException("Not a JSON object");
    }
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private List<Object> listValue() {
    if (!(value instanceof List)) {
      throw new IllegalStateException("Not a JSON array");
    }
    return (List<Object>) value;
  }
}
