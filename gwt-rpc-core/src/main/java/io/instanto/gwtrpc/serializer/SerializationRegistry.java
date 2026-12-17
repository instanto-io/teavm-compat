package io.instanto.gwtrpc.serializer;

import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.TypePolicy;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Maps serialized type names and wire type signatures to serializers.
 *
 * <p>The registry is populated explicitly. TeaVM applications must not rely on classpath scanning.
 */
public final class SerializationRegistry {

  private final SerializationPolicy policy;
  private final Map<String, TypeSerializer<?>> byTypeName = new LinkedHashMap<>();

  public SerializationRegistry(SerializationPolicy policy) {
    this.policy = policy;
  }

  /** Creates a registry with all built-in GWT/JDK serializers registered. */
  public static SerializationRegistry standard(SerializationPolicy policy) {
    SerializationRegistry registry = new SerializationRegistry(policy);
    BuiltinSerializers.registerAll(registry);
    return registry;
  }

  public SerializationPolicy policy() {
    return policy;
  }

  public SerializationRegistry register(TypeSerializer<?> serializer) {
    TypeSerializer<?> previous = byTypeName.put(serializer.typeName(), serializer);
    if (previous != null && previous != serializer) {
      throw new IllegalArgumentException(
          "A serializer for " + serializer.typeName() + " is already registered");
    }
    return this;
  }

  public TypeSerializer<?> serializerForTypeName(String typeName) {
    return byTypeName.get(typeName);
  }

  public TypeSerializer<?> serializerForTypeSignature(String typeSignature) {
    // The policy is the allow-list for wire types. An exact policy entry wins. The only fallback
    // is for built-in server failures whose own known signature is embedded in the wire name (for
    // example IncompatibleRemoteServiceException), never for an arbitrary type-name match.
    TypePolicy entry = policy.forTypeSignature(typeSignature);
    if (entry != null) {
      return byTypeName.get(entry.typeName());
    }
    int slash = typeSignature.lastIndexOf('/');
    if (slash > 0) {
      TypeSerializer<?> serializer = byTypeName.get(typeSignature.substring(0, slash));
      if (serializer != null
          && typeSignature.substring(slash + 1).equals(serializer.serializationSignature())) {
        return serializer;
      }
    }
    return null;
  }

  /**
   * Returns the serializer that corresponds to the value's runtime type. Enums are keyed by their
   * declaring class, matching GWT's wire format.
   */
  @SuppressWarnings("unchecked")
  public <T> TypeSerializer<T> serializerForObject(T value) {
    return (TypeSerializer<T>) byTypeName.get(typeNameForObject(value));
  }

  public String typeNameForObject(Object value) {
    if (value == null) {
      throw new IllegalArgumentException("value is null");
    }
    if (value instanceof Enum<?>) {
      return ((Enum<?>) value).getDeclaringClass().getName();
    }
    return value.getClass().getName();
  }

  public String encodedTypeSignature(String typeName) {
    return policy.encodedTypeSignature(typeName);
  }

  public boolean knows(String typeName) {
    return byTypeName.containsKey(typeName);
  }

  void requireKnown(String typeName) {
    if (!byTypeName.containsKey(typeName)) {
      throw new SerializationException("No serializer registered for " + typeName);
    }
  }
}
