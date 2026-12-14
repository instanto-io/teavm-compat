package io.instanto.gwtrpc.policy;

/** One entry of a GWT serialization policy. */
public final class TypePolicy {

  private final String typeName;
  private final boolean fieldSerializable;
  private final boolean instantiable;
  private final boolean fieldDeserializable;
  private final boolean instantiableOnServer;
  private final String typeId;
  private final String signature;

  public TypePolicy(
      String typeName,
      boolean fieldSerializable,
      boolean instantiable,
      boolean fieldDeserializable,
      boolean instantiableOnServer,
      String typeId,
      String signature) {
    this.typeName = typeName;
    this.fieldSerializable = fieldSerializable;
    this.instantiable = instantiable;
    this.fieldDeserializable = fieldDeserializable;
    this.instantiableOnServer = instantiableOnServer;
    this.typeId = typeId;
    this.signature = signature;
  }

  /** Binary Java class name, for example {@code java.util.ArrayList}. */
  public String typeName() {
    return typeName;
  }

  public boolean fieldSerializable() {
    return fieldSerializable;
  }

  public boolean instantiable() {
    return instantiable;
  }

  public boolean fieldDeserializable() {
    return fieldDeserializable;
  }

  public boolean instantiableOnServer() {
    return instantiableOnServer;
  }

  /** The {@code typeId} column. {@code "_"} marks a service interface. */
  public String typeId() {
    return typeId;
  }

  /** The CRC32 signature column, or {@code null} for a legacy two-column entry. */
  public String signature() {
    return signature;
  }

  public boolean isServiceInterface() {
    return "_".equals(typeId);
  }
}
