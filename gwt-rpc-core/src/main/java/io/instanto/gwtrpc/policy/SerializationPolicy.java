package io.instanto.gwtrpc.policy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parsed form of a GWT {@code .gwt.rpc} serialization policy.
 *
 * <p>The policy decides which types may cross the wire and supplies the CRC32-derived type
 * signature that the server validates on every object. A client does not need reflection to use it:
 * the encoded signature is copied verbatim from the policy.
 */
public final class SerializationPolicy {

  private final Map<String, TypePolicy> byTypeName;
  private final Map<String, TypePolicy> byEncodedSignature;
  private final boolean serializeFinalFields;

  SerializationPolicy(
      Map<String, TypePolicy> byTypeName,
      Map<String, TypePolicy> byEncodedSignature,
      boolean serializeFinalFields) {
    this.byTypeName = Collections.unmodifiableMap(new LinkedHashMap<>(byTypeName));
    this.byEncodedSignature = Collections.unmodifiableMap(new LinkedHashMap<>(byEncodedSignature));
    this.serializeFinalFields = serializeFinalFields;
  }

  public boolean serializeFinalFields() {
    return serializeFinalFields;
  }

  public boolean hasType(String typeName) {
    return byTypeName.containsKey(typeName);
  }

  public TypePolicy type(String typeName) {
    return byTypeName.get(typeName);
  }

  public TypePolicy forEncodedSignature(String encodedSignature) {
    return byEncodedSignature.get(encodedSignature);
  }

  /**
   * Returns the value written into the wire's type-signature slot for a serializable type, for
   * example {@code java.lang.String/2004016611}.
   */
  public String encodedTypeSignature(String typeName) {
    TypePolicy policy = byTypeName.get(typeName);
    if (policy == null) {
      throw new IllegalArgumentException(
          "Type '" + typeName + "' is not present in the serialization policy");
    }
    if (policy.typeId() != null && !policy.isServiceInterface()) {
      return policy.typeId();
    }
    if (policy.signature() == null) {
      return typeName;
    }
    return typeName + "/" + policy.signature();
  }

  /**
   * Resolves a wire type signature to the policy entry. Only exact policy entries match: a
   * signature with a different CRC is not the type the policy allowed.
   */
  public TypePolicy forTypeSignature(String encodedSignature) {
    return byEncodedSignature.get(encodedSignature);
  }

  Map<String, TypePolicy> byTypeName() {
    return byTypeName;
  }
}
