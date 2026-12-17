package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.serializer.TypeSerializer;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the value portion of a GWT-RPC response.
 *
 * <p>GWT writes responses back-to-front so that the JavaScript client can pop values from an array.
 * This reader keeps the same model: values are consumed from the end of the parsed token list.
 */
public final class SerializationStreamReader {

  private final StreamPayload payload;
  private final SerializationRegistry registry;
  private final ReadGuard guard;
  private final List<String> values;
  private final List<String> strings;
  private final List<Object> decodedObjects = new ArrayList<>();
  private int cursor;

  public SerializationStreamReader(StreamPayload payload, SerializationRegistry registry) {
    this(payload, registry, null);
  }

  /**
   * Creates a reader that asks {@code guard} before instantiating each object. A server uses this
   * to apply the serialization policy to every type a request names.
   */
  public SerializationStreamReader(
      StreamPayload payload, SerializationRegistry registry, ReadGuard guard) {
    this.payload = payload;
    this.registry = registry;
    this.guard = guard;
    this.values = payload.values();
    this.strings = payload.strings();
    this.cursor = values.size();
  }

  public StreamPayload payload() {
    return payload;
  }

  public SerializationRegistry registry() {
    return registry;
  }

  /** Number of unread value tokens. */
  public int remaining() {
    return cursor;
  }

  /** True while unread values remain. */
  public boolean hasValue() {
    return cursor > 0;
  }

  public boolean readBoolean() {
    return !"0".equals(nextToken());
  }

  public byte readByte() {
    return (byte) readInt();
  }

  public char readChar() {
    return (char) readInt();
  }

  public double readDouble() {
    String token = nextToken();
    if ("NaN".equals(token)) {
      return Double.NaN;
    }
    if ("Infinity".equals(token)) {
      return Double.POSITIVE_INFINITY;
    }
    if ("-Infinity".equals(token)) {
      return Double.NEGATIVE_INFINITY;
    }
    try {
      return Double.parseDouble(token);
    } catch (NumberFormatException e) {
      throw new SerializationException("Invalid double token '" + token + "'", e);
    }
  }

  public float readFloat() {
    return (float) readDouble();
  }

  public int readInt() {
    String token = nextToken();
    try {
      return Integer.parseInt(token);
    } catch (NumberFormatException e) {
      throw new SerializationException("Invalid int token '" + token + "'", e);
    }
  }

  public long readLong() {
    return longFromBase64(nextToken());
  }

  public short readShort() {
    return (short) readInt();
  }

  public String readString() {
    int index = readInt();
    if (index == 0) {
      return null;
    }
    if (index < 0 || index > strings.size()) {
      throw new SerializationException(
          "String table index " + index + " is outside 1.." + strings.size());
    }
    return strings.get(index - 1);
  }

  /**
   * Reads an object value. The wire payload carries the exact serialized type signature, so the
   * registry decides how to instantiate it.
   */
  public Object readObject() {
    int token = readInt();
    if (token == 0) {
      return null;
    }
    if (token < 0) {
      int index = -token - 1;
      if (index < 0 || index >= decodedObjects.size()) {
        throw new SerializationException("Invalid object back-reference " + token);
      }
      return decodedObjects.get(index);
    }

    if (token > strings.size()) {
      throw new SerializationException(
          "Type signature index " + token + " is outside 1.." + strings.size());
    }
    String typeSignature = strings.get(token - 1);
    TypeSerializer<?> serializer = registry.serializerForTypeSignature(typeSignature);
    if (serializer == null) {
      if (guard != null) {
        // Let a server-side guard reject a known type with its more specific policy message
        // (for example an invalid signature) instead of a generic missing-serializer error.
        int slash = typeSignature.lastIndexOf('/');
        String typeName = slash < 0 ? typeSignature : typeSignature.substring(0, slash);
        TypeSerializer<?> candidate = registry.serializerForTypeName(typeName);
        if (candidate != null) {
          guard.checkRead(typeSignature, candidate);
        }
      }
      throw new SerializationException(
          "No GWT-RPC serializer registered for type signature '" + typeSignature + "'");
    }
    if (guard != null) {
      guard.checkRead(typeSignature, serializer);
    }

    // Reserve the index before reading fields so self-references resolve the
    // same way they do in GWT's client reader.
    int objectIndex = decodedObjects.size();
    decodedObjects.add(null);
    Object instance = serializer.instantiate(this);
    decodedObjects.set(objectIndex, instance);
    readFields(serializer, instance);
    return instance;
  }

  /**
   * Reads an object that must be an instance of {@code expected}, as generated code does for every
   * parameter, field and return value. The check is made here, not left to a cast: TeaVM's
   * JavaScript output does not check casts, so a request carrying the wrong type would otherwise
   * reach the service. The message is GWT's.
   *
   * @param declared the declared type as source names it, such as {@code
   *     java.util.List<java.lang.String>}
   */
  @SuppressWarnings("unchecked")
  public <T> T readObject(Class<T> expected, String declared) {
    Object value = readObject();
    if (value != null && !expected.isInstance(value)) {
      throw new SerializationException(
          "Attempt to deserialize an object of type "
              + value.getClass()
              + " when an object of type "
              + declared
              + " is expected");
    }
    return (T) value;
  }

  @SuppressWarnings("unchecked")
  public <T> T readObject(TypeSerializer<T> expected) {
    Object value = readObject();
    if (value == null) {
      return null;
    }
    return (T) value;
  }

  @SuppressWarnings("unchecked")
  private void readFields(TypeSerializer<?> serializer, Object instance) {
    ((TypeSerializer<Object>) serializer).deserialize(this, instance);
  }

  private String nextToken() {
    if (cursor == 0) {
      throw new SerializationException("GWT-RPC response has no more values");
    }
    return values.get(--cursor);
  }

  /** GWT's base64 variant for longs. */
  public static long longFromBase64(String value) {
    if (value.isEmpty()) {
      throw new SerializationException("Empty long token");
    }
    long result = 0;
    for (int i = 0; i < value.length(); i++) {
      char digit = value.charAt(i);
      int decoded;
      if (digit >= 'A' && digit <= 'Z') {
        decoded = digit - 'A';
      } else if (digit >= 'a' && digit <= 'z') {
        decoded = digit - 'a' + 26;
      } else if (digit >= '0' && digit <= '9') {
        decoded = digit - '0' + 52;
      } else if (digit == '$') {
        decoded = 62;
      } else if (digit == '_') {
        decoded = 63;
      } else {
        throw new SerializationException("Invalid long digit '" + digit + "' in '" + value + "'");
      }
      result = (result << 6) | decoded;
    }
    return result;
  }
}
