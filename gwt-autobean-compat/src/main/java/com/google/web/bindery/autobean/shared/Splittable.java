package com.google.web.bindery.autobean.shared;

import java.util.List;

/** A JSON-compatible value tree. */
public interface Splittable {
  Splittable NULL = StringQuoter.nullValue();

  boolean asBoolean();

  double asNumber();

  void assign(Splittable parent, int index);

  void assign(Splittable parent, String propertyName);

  String asString();

  Splittable deepCopy();

  Splittable get(int index);

  Splittable get(String key);

  String getPayload();

  List<String> getPropertyKeys();

  Object getReified(String key);

  boolean isBoolean();

  boolean isIndexed();

  boolean isKeyed();

  boolean isNull(int index);

  boolean isNull(String key);

  boolean isNumber();

  boolean isReified(String key);

  boolean isString();

  boolean isUndefined(String key);

  void removeReified(String key);

  void setReified(String key, Object object);

  void setSize(int i);

  int size();
}
