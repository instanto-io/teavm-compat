package io.instanto.gwtrpc.serializer;

import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/**
 * Encodes and decodes one serializable type.
 *
 * <p>Implementations are generated at build time for application DTOs. Hand written implementations
 * exist for the JDK types GWT-RPC understands. Implementations must not use reflection: TeaVM does
 * not support it.
 *
 * <p>The three methods mirror GWT's {@code CustomFieldSerializer}: {@link #instantiate} consumes
 * any value-type payload (a String, a boxed primitive, a long, an array length), then the reader
 * remembers the instance and calls {@link #deserialize} for fields.
 */
public interface TypeSerializer<T> {

  /**
   * The serialized type name: a binary class name such as {@code com.example.Person}, or an array
   * name such as {@code [Ljava.lang.String;}.
   */
  String typeName();

  /**
   * The CRC32 serialization signature GWT's server computes for this type by reflection, as a
   * decimal string, or {@code null} if the serializer does not know it.
   *
   * <p>A server uses it to check the signature a client sends and to sign the objects it returns.
   * Without it the server falls back to the serialization policy's signature column. Generated
   * serializers compute it at build time from the same fields GWT reads.
   */
  default String serializationSignature() {
    return null;
  }

  T instantiate(SerializationStreamReader reader);

  void deserialize(SerializationStreamReader reader, T instance);

  void serialize(SerializationStreamWriter writer, T instance);
}
