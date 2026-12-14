package com.google.web.bindery.requestfactory.shared;

import com.google.web.bindery.autobean.shared.Splittable;

/**
 * A ProxyStore provides a {@link ProxySerializer} with access to a low-level persistence mechanism.
 * The ProxyStore does not need to interpret the data.
 */
public interface ProxyStore {
  Splittable get(String key);

  int nextId();

  void put(String key, Splittable value);
}
