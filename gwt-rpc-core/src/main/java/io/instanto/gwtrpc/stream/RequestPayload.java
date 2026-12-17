package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.SerializationException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parsed form of a GWT-RPC request body, the server-side mirror of {@link
 * SerializationStreamWriter#finish()}.
 *
 * <pre>
 * version|flags|stringCount|string...|value...|
 * </pre>
 *
 * <p>Tokens are separated by {@code |}; text after the last separator is ignored, as in GWT's
 * {@code ServerSerializationStreamReader}. String table entries are unquoted ({@code \0}, {@code
 * \!}, {@code \\}, {@code \}{@code uXXXX}). Values are stored reversed so that {@link
 * SerializationStreamReader} reads them front to back.
 */
public final class RequestPayload implements StreamPayload {

  /** Oldest request version a GWT server accepts. Version 5 encodes longs as two doubles. */
  public static final int MIN_VERSION = 5;

  /** Newest request version a GWT server accepts. */
  public static final int MAX_VERSION = 8;

  public static final int FLAG_ELIDE_TYPE_NAMES = 0x1;
  public static final int FLAG_RPC_TOKEN_INCLUDED = 0x2;
  private static final int VALID_FLAGS = FLAG_ELIDE_TYPE_NAMES | FLAG_RPC_TOKEN_INCLUDED;

  private final int version;
  private final int flags;
  private final List<String> strings;
  private final List<String> values;

  private RequestPayload(int version, int flags, List<String> strings, List<String> values) {
    this.version = version;
    this.flags = flags;
    this.strings = Collections.unmodifiableList(strings);
    this.values = Collections.unmodifiableList(values);
  }

  /**
   * Parses a request body.
   *
   * @throws IncompatibleStreamException for a malformed body, an unsupported version or unknown
   *     flags, which a GWT server reports to the client as an {@code
   *     IncompatibleRemoteServiceException}
   */
  public static RequestPayload parse(String body) {
    if (body == null) {
      throw new NullPointerException("encodedRequest cannot be null");
    }
    if (body.isEmpty()) {
      throw new IllegalArgumentException("encodedRequest cannot be empty");
    }

    List<String> tokens = new ArrayList<>();
    int index = 0;
    int next;
    while ((next = body.indexOf('|', index)) != -1) {
      tokens.add(body.substring(index, next));
      index = next + 1;
    }
    if (index == 0) {
      int digits = 0;
      while (digits < body.length() && Character.isDigit(body.charAt(digits))) {
        digits++;
      }
      if (digits == 0) {
        throw new IncompatibleStreamException(
            "Malformed or old RPC message received - expecting version between "
                + MIN_VERSION
                + " and "
                + MAX_VERSION);
      }
      throw new IncompatibleStreamException(
          "Expecting version between "
              + MIN_VERSION
              + " and "
              + MAX_VERSION
              + " from client, got "
              + body.substring(0, digits)
              + ".");
    }

    Cursor cursor = new Cursor(tokens);
    int version = cursor.nextInt();
    int flags = cursor.nextInt();
    if (version < MIN_VERSION || version > MAX_VERSION) {
      throw new IncompatibleStreamException(
          "Expecting version between "
              + MIN_VERSION
              + " and "
              + MAX_VERSION
              + " from client, got "
              + version
              + ".");
    }
    if (version == MIN_VERSION) {
      // Version 5 writes longs as a pair of doubles. No GWT release since 2.0 sends it.
      throw new IncompatibleStreamException(
          "GWT-RPC request version " + MIN_VERSION + " is not supported");
    }
    if ((flags | VALID_FLAGS) != VALID_FLAGS) {
      throw new IncompatibleStreamException("Got an unknown flag from client: " + flags);
    }

    int count = cursor.nextInt();
    if (count < 0 || count > tokens.size()) {
      throw new SerializationException(
          "Expected " + count + " string table elements; received fewer");
    }
    List<String> strings = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      strings.add(unquote(cursor.next()));
    }

    List<String> values = new ArrayList<>(tokens.size() - cursor.index);
    for (int i = tokens.size() - 1; i >= cursor.index; i--) {
      values.add(tokens.get(i));
    }
    return new RequestPayload(version, flags, strings, values);
  }

  @Override
  public List<String> values() {
    return values;
  }

  @Override
  public List<String> strings() {
    return strings;
  }

  @Override
  public int flags() {
    return flags;
  }

  @Override
  public int version() {
    return version;
  }

  public boolean hasFlags(int mask) {
    return (flags & mask) == mask;
  }

  /** Reverses {@link SerializationStreamWriter#quoteString}. */
  static String unquote(String value) {
    int backslash = value.indexOf('\\');
    if (backslash < 0) {
      return value;
    }
    StringBuilder out = new StringBuilder(value.length());
    int position = 0;
    while (backslash >= 0) {
      out.append(value, position, backslash);
      if (++backslash == value.length()) {
        throw new SerializationException("Unmatched backslash: \"" + value + "\"");
      }
      char ch = value.charAt(backslash);
      position = backslash + 1;
      switch (ch) {
        case '0':
          out.append('\u0000');
          break;
        case '!':
          out.append('|');
          break;
        case '\\':
          out.append('\\');
          break;
        case 'u':
          if (backslash + 5 > value.length()) {
            throw new SerializationException(
                "Invalid Unicode escape sequence in \"" + value + "\"");
          }
          try {
            out.append((char) Integer.parseInt(value.substring(backslash + 1, backslash + 5), 16));
          } catch (NumberFormatException e) {
            throw new SerializationException(
                "Invalid Unicode escape sequence in \"" + value + "\"");
          }
          position += 4;
          break;
        default:
          throw new SerializationException(
              "Unexpected escape character " + ch + " after backslash: \"" + value + "\"");
      }
      backslash = value.indexOf('\\', position);
    }
    out.append(value, position, value.length());
    return out.toString();
  }

  private static final class Cursor {
    private final List<String> tokens;
    private int index;

    Cursor(List<String> tokens) {
      this.tokens = tokens;
    }

    String next() {
      if (index >= tokens.size()) {
        throw new SerializationException("Too few tokens in RPC request");
      }
      return tokens.get(index++);
    }

    int nextInt() {
      String token = next();
      try {
        return Integer.parseInt(token);
      } catch (NumberFormatException e) {
        throw new SerializationException("Invalid int token '" + token + "'", e);
      }
    }
  }
}
