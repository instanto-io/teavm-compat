package io.instanto.gwtrpc.serializer;

import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/**
 * Serializes a JDK exception with the one field GWT sends for {@link Throwable}: {@code
 * detailMessage}.
 *
 * <p>GWT only serializes {@code Throwable.detailMessage}; stack traces are not part of the wire
 * format. Subclasses usually add no fields, so a single message string is the complete payload for
 * the standard exception types. DTO exceptions with extra fields need a generated serializer
 * instead.
 */
public final class ThrowableSerializer<T extends Throwable> implements TypeSerializer<T> {

  /** Creates an exception with the given message. */
  public interface Factory<T extends Throwable> {
    T create(String message);
  }

  private final String typeName;
  private final Factory<T> factory;
  private final String signature;

  public ThrowableSerializer(String typeName, Factory<T> factory) {
    this(typeName, factory, null);
  }

  /**
   * @param signature the GWT serialization signature, or {@code null}
   */
  public ThrowableSerializer(String typeName, Factory<T> factory, String signature) {
    this.typeName = typeName;
    this.factory = factory;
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
    return factory.create(reader.readString());
  }

  @Override
  public void deserialize(SerializationStreamReader reader, T instance) {
    // The value was read by instantiate().
  }

  @Override
  public void serialize(SerializationStreamWriter writer, T instance) {
    writer.writeString(instance.getMessage());
  }
}
