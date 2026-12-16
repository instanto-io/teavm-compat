package io.instanto.gwtrpc.serializer;

import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/**
 * Serializes an enum by ordinal, which is GWT-RPC's wire format for enums.
 *
 * <p>Generated registries create one instance per enum type:
 *
 * <pre>
 * registry.register(new EnumSerializer&lt;&gt;("com.example.Color", Color.values()));
 * </pre>
 */
public final class EnumSerializer<T extends Enum<T>> implements TypeSerializer<T> {

  private final String typeName;
  private final T[] constants;
  private final String signature;

  public EnumSerializer(String typeName, T[] constants) {
    this(typeName, constants, null);
  }

  /**
   * @param signature the GWT serialization signature, or {@code null}
   */
  public EnumSerializer(String typeName, T[] constants, String signature) {
    this.typeName = typeName;
    this.constants = constants.clone();
    this.signature = signature;
  }

  @Override
  public String serializationSignature() {
    return signature;
  }

  @Override
  public String typeName() {
    return typeName;
  }

  @Override
  public T instantiate(SerializationStreamReader reader) {
    int ordinal = reader.readInt();
    if (ordinal < 0 || ordinal >= constants.length) {
      throw new SerializationException("Enum ordinal " + ordinal + " is outside " + typeName);
    }
    return constants[ordinal];
  }

  @Override
  public void deserialize(SerializationStreamReader reader, T instance) {
    // The value was read by instantiate().
  }

  @Override
  public void serialize(SerializationStreamWriter writer, T instance) {
    writer.writeInt(instance.ordinal());
  }
}
