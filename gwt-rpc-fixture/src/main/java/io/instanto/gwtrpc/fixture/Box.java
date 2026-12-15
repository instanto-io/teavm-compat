package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.client.rpc.IsSerializable;
import java.util.List;

/**
 * Generic DTO. GWT erases {@code T} to {@code Object} in the serialization signature and field
 * payload, so the generated serializer can follow the erased field type without being generic
 * itself.
 */
public class Box<T> implements IsSerializable {

  public String label;
  public T value;
  public List<T> values;

  public Box() {}
}
