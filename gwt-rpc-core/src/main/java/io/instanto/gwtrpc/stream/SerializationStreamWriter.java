package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.serializer.TypeSerializer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the request body of a GWT-RPC v7 call.
 *
 * <p>The writer is deliberately independent of GWT and Verrai. It appends tokens in wire order and
 * finalizes a {@code 7|0|stringCount|...} payload.
 *
 * <p>Typical generated code:
 *
 * <pre>
 * SerializationStreamWriter out = new SerializationStreamWriter(policy, registry);
 * out.prepareToWrite(moduleBase, strongName);
 * out.beginCall("com.example.MyService", "hello", "java.lang.String");
 * out.writeObject(name);
 * String body = out.finish();
 * </pre>
 */
public final class SerializationStreamWriter {

  public static final int VERSION = 7;

  private final SerializationPolicy policy;
  private final SerializationRegistry registry;

  private final StringBuilder payload = new StringBuilder();
  private final List<String> stringTable = new ArrayList<>();
  private final Map<String, Integer> stringIndexes = new HashMap<>();
  private final List<Object> objects = new ArrayList<>();

  private int flags;
  private boolean prepared;

  public SerializationStreamWriter(SerializationPolicy policy, SerializationRegistry registry) {
    this.policy = policy;
    this.registry = registry;
  }

  public SerializationPolicy policy() {
    return policy;
  }

  public SerializationRegistry registry() {
    return registry;
  }

  /**
   * Starts a new request. Must be called before any other write method.
   *
   * @param moduleBaseUrl the absolute GWT module base, including the trailing slash
   * @param strongName the serialization policy strong name of the deployed service
   */
  public void prepareToWrite(String moduleBaseUrl, String strongName) {
    payload.setLength(0);
    stringTable.clear();
    stringIndexes.clear();
    objects.clear();
    flags = 0;
    prepared = true;

    // GWT stores these as strings 1 and 2. The server uses them to locate the
    // serialization policy.
    writeString(moduleBaseUrl);
    writeString(strongName);
  }

  /**
   * Writes the service interface, method and parameter type names. The server uses the names to
   * look up the reflective {@code Method} before it reads parameter values.
   */
  public void beginCall(String serviceInterface, String methodName, String... parameterTypeNames) {
    checkPrepared();
    writeString(serviceInterface);
    writeString(methodName);
    writeInt(parameterTypeNames.length);
    for (String parameterTypeName : parameterTypeNames) {
      writeString(parameterTypeName);
    }
  }

  /** Finalizes the request body. */
  public String finish() {
    checkPrepared();
    StringBuilder out = new StringBuilder(payload.length() + stringTable.size() * 16 + 64);
    out.append(VERSION).append('|');
    out.append(flags).append('|');
    out.append(stringTable.size()).append('|');
    for (String value : stringTable) {
      out.append(quoteString(value)).append('|');
    }
    out.append(payload);
    return out.toString();
  }

  public void writeBoolean(boolean value) {
    append(value ? "1" : "0");
  }

  public void writeByte(byte value) {
    append(String.valueOf(value));
  }

  public void writeChar(char value) {
    // GWT transmits chars as ints.
    append(String.valueOf((int) value));
  }

  public void writeDouble(double value) {
    append(String.valueOf(value));
  }

  public void writeFloat(float value) {
    writeDouble(value);
  }

  public void writeInt(int value) {
    append(String.valueOf(value));
  }

  public void writeLong(long value) {
    append(longToBase64(value));
  }

  public void writeShort(short value) {
    append(String.valueOf(value));
  }

  public void writeString(String value) {
    checkPrepared();
    writeInt(addString(value));
  }

  /**
   * Writes an object using its runtime type. The type signature and the field payload are supplied
   * by the registry.
   */
  public void writeObject(Object value) {
    checkPrepared();
    if (value == null) {
      // Null is the string-table index zero.
      writeString(null);
      return;
    }

    int previousIndex = indexOfObject(value);
    if (previousIndex >= 0) {
      writeInt(-(previousIndex + 1));
      return;
    }
    objects.add(value);

    TypeSerializer<Object> serializer = registry.serializerForObject(value);
    if (serializer == null) {
      throw new SerializationException(
          "No GWT-RPC serializer registered for "
              + value.getClass().getName()
              + " (type name "
              + registry.typeNameForObject(value)
              + ")");
    }
    writeString(policy.encodedTypeSignature(serializer.typeName()));
    serializer.serialize(this, value);
  }

  /**
   * Writes an object with a known serializer. Use this when the declared type is final or when the
   * value must be encoded as exactly the serializer's type. For polymorphic fields use {@link
   * #writeObject(Object)} so the runtime type signature is sent.
   */
  @SuppressWarnings("unchecked")
  public <T> void writeObject(T value, TypeSerializer<T> serializer) {
    checkPrepared();
    if (value == null) {
      writeString(null);
      return;
    }

    int previousIndex = indexOfObject(value);
    if (previousIndex >= 0) {
      writeInt(-(previousIndex + 1));
      return;
    }
    objects.add(value);

    writeString(policy.encodedTypeSignature(serializer.typeName()));
    serializer.serialize(this, value);
  }

  public int flags() {
    return flags;
  }

  public void setFlags(int flags) {
    this.flags = flags;
  }

  private void append(String token) {
    checkPrepared();
    payload.append(token).append('|');
  }

  private int addString(String value) {
    if (value == null) {
      return 0;
    }
    Integer existing = stringIndexes.get(value);
    if (existing != null) {
      return existing;
    }
    stringTable.add(value);
    int index = stringTable.size();
    stringIndexes.put(value, index);
    return index;
  }

  private int indexOfObject(Object value) {
    // GWT uses identity semantics here. A linear scan keeps the runtime free
    // of IdentityHashMap and is fine for RPC argument graphs.
    for (int i = 0; i < objects.size(); i++) {
      if (objects.get(i) == value) {
        return i;
      }
    }
    return -1;
  }

  private void checkPrepared() {
    if (!prepared) {
      throw new IllegalStateException("prepareToWrite() must be called first");
    }
  }

  /**
   * Quotes a string for the client-to-server string table. The server's {@code
   * deserializeStringTable} understands {@code \0}, {@code \!}, {@code \\} and {@code \\uXXXX}.
   */
  public static String quoteString(String value) {
    StringBuilder out = null;
    int length = value.length();
    for (int i = 0; i < length; i++) {
      char ch = value.charAt(i);
      String replacement = null;
      if (ch == '\u0000') {
        replacement = "\\0";
      } else if (ch == '\\') {
        replacement = "\\\\";
      } else if (ch == '|') {
        replacement = "\\!";
      } else if (ch >= '\u0080') {
        replacement = "\\u" + hex4(ch);
      }
      if (replacement != null) {
        if (out == null) {
          out = new StringBuilder(length + 16);
          out.append(value, 0, i);
        }
        out.append(replacement);
      } else if (out != null) {
        out.append(ch);
      }
    }
    return out == null ? value : out.toString();
  }

  /**
   * GWT's base64 variant for longs: A-Z a-z 0-9 $ _, most significant digit first, with no leading
   * zero digits.
   */
  public static String longToBase64(long value) {
    int low = (int) (value & 0xffffffffL);
    int high = (int) (value >>> 32);

    StringBuilder out = new StringBuilder(11);
    boolean haveNonZero = base64Append(out, (high >> 28) & 0xf, false);
    haveNonZero = base64Append(out, (high >> 22) & 0x3f, haveNonZero);
    haveNonZero = base64Append(out, (high >> 16) & 0x3f, haveNonZero);
    haveNonZero = base64Append(out, (high >> 10) & 0x3f, haveNonZero);
    haveNonZero = base64Append(out, (high >> 4) & 0x3f, haveNonZero);
    int middle = ((high & 0xf) << 2) | ((low >> 30) & 0x3);
    haveNonZero = base64Append(out, middle, haveNonZero);
    haveNonZero = base64Append(out, (low >> 24) & 0x3f, haveNonZero);
    haveNonZero = base64Append(out, (low >> 18) & 0x3f, haveNonZero);
    haveNonZero = base64Append(out, (low >> 12) & 0x3f, haveNonZero);
    base64Append(out, (low >> 6) & 0x3f, haveNonZero);
    base64Append(out, low & 0x3f, true);
    return out.toString();
  }

  private static boolean base64Append(StringBuilder out, int digit, boolean haveNonZero) {
    if (digit > 0) {
      haveNonZero = true;
    }
    if (haveNonZero) {
      int ch;
      if (digit < 26) {
        ch = 'A' + digit;
      } else if (digit < 52) {
        ch = 'a' + digit - 26;
      } else if (digit < 62) {
        ch = '0' + digit - 52;
      } else if (digit == 62) {
        ch = '$';
      } else {
        ch = '_';
      }
      out.append((char) ch);
    }
    return haveNonZero;
  }

  private static String hex4(char ch) {
    char[] digits = "0123456789ABCDEF".toCharArray();
    return new String(
        new char[] {
          digits[(ch >> 12) & 0xf],
          digits[(ch >> 8) & 0xf],
          digits[(ch >> 4) & 0xf],
          digits[ch & 0xf]
        });
  }
}
