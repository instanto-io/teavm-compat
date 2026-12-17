package io.instanto.requestfactory.json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON codec for RequestFactory payloads.
 *
 * <p>Returns {@link Map}, {@link List}, {@link String}, {@link Double}, {@link Long}, {@link
 * Boolean} or {@code null}. No reflection and no third-party dependency, so it is TeaVM-safe.
 */
public final class Json {

  private final String source;
  private int index;

  private Json(String source) {
    this.source = source;
  }

  public static Object parse(String source) {
    Json parser = new Json(source);
    parser.skipSpace();
    Object value = parser.readValue();
    parser.skipSpace();
    if (parser.index != source.length()) {
      throw parser.error("trailing content");
    }
    return value;
  }

  @SuppressWarnings("unchecked")
  public static Map<String, Object> parseObject(String source) {
    Object value = parse(source);
    if (!(value instanceof Map)) {
      throw new IllegalArgumentException("Expected a JSON object");
    }
    return (Map<String, Object>) value;
  }

  public static String stringify(Object value) {
    StringBuilder out = new StringBuilder();
    writeValue(out, value);
    return out.toString();
  }

  private Object readValue() {
    if (index >= source.length()) {
      throw error("unexpected end of input");
    }
    char ch = source.charAt(index);
    switch (ch) {
      case '{':
        return readObject();
      case '[':
        return readArray();
      case '"':
        return readString();
      case 't':
        expect("true");
        return Boolean.TRUE;
      case 'f':
        expect("false");
        return Boolean.FALSE;
      case 'n':
        expect("null");
        return null;
      default:
        return readNumber();
    }
  }

  private Map<String, Object> readObject() {
    Map<String, Object> object = new LinkedHashMap<>();
    index++;
    skipSpace();
    if (peek('}')) {
      index++;
      return object;
    }
    while (true) {
      skipSpace();
      String key = readString();
      skipSpace();
      expect(':');
      index++;
      skipSpace();
      object.put(key, readValue());
      skipSpace();
      if (peek('}')) {
        index++;
        return object;
      }
      expect(',');
      index++;
    }
  }

  private List<Object> readArray() {
    List<Object> array = new ArrayList<>();
    index++;
    skipSpace();
    if (peek(']')) {
      index++;
      return array;
    }
    while (true) {
      skipSpace();
      array.add(readValue());
      skipSpace();
      if (peek(']')) {
        index++;
        return array;
      }
      expect(',');
      index++;
    }
  }

  private String readString() {
    expect('"');
    index++;
    StringBuilder out = new StringBuilder();
    while (index < source.length()) {
      char ch = source.charAt(index++);
      if (ch == '"') {
        return out.toString();
      }
      if (ch != '\\') {
        out.append(ch);
        continue;
      }
      if (index >= source.length()) {
        throw error("unterminated escape");
      }
      char escape = source.charAt(index++);
      switch (escape) {
        case '"':
        case '\\':
        case '/':
          out.append(escape);
          break;
        case 'b':
          out.append('\b');
          break;
        case 'f':
          out.append('\f');
          break;
        case 'n':
          out.append('\n');
          break;
        case 'r':
          out.append('\r');
          break;
        case 't':
          out.append('\t');
          break;
        case 'u':
          out.append((char) readHex4());
          break;
        default:
          throw error("unsupported escape \\" + escape);
      }
    }
    throw error("unterminated string");
  }

  private int readHex4() {
    if (index + 4 > source.length()) {
      throw error("truncated unicode escape");
    }
    int value = 0;
    for (int i = 0; i < 4; i++) {
      int digit = Character.digit(source.charAt(index++), 16);
      if (digit < 0) {
        throw error("invalid unicode escape");
      }
      value = (value << 4) | digit;
    }
    return value;
  }

  private Object readNumber() {
    int start = index;
    if (peek('-')) {
      index++;
    }
    while (index < source.length() && Character.isDigit(source.charAt(index))) {
      index++;
    }
    boolean decimal = false;
    if (index < source.length() && source.charAt(index) == '.') {
      decimal = true;
      index++;
      while (index < source.length() && Character.isDigit(source.charAt(index))) {
        index++;
      }
    }
    if (index < source.length() && (source.charAt(index) == 'e' || source.charAt(index) == 'E')) {
      decimal = true;
      index++;
      if (index < source.length() && (source.charAt(index) == '+' || source.charAt(index) == '-')) {
        index++;
      }
      while (index < source.length() && Character.isDigit(source.charAt(index))) {
        index++;
      }
    }
    String token = source.substring(start, index);
    if (token.isEmpty() || "-".equals(token)) {
      throw error("invalid number");
    }
    if (!decimal) {
      try {
        return Long.parseLong(token);
      } catch (NumberFormatException ignored) {
        // fall through to double
      }
    }
    return Double.parseDouble(token);
  }

  private void skipSpace() {
    while (index < source.length() && Character.isWhitespace(source.charAt(index))) {
      index++;
    }
  }

  private boolean peek(char expected) {
    return index < source.length() && source.charAt(index) == expected;
  }

  private void expect(char expected) {
    if (!peek(expected)) {
      throw error("expected '" + expected + "'");
    }
  }

  private void expect(String token) {
    if (!source.startsWith(token, index)) {
      throw error("expected " + token);
    }
    index += token.length();
  }

  private IllegalArgumentException error(String message) {
    return new IllegalArgumentException("Invalid JSON at " + index + ": " + message);
  }

  @SuppressWarnings("unchecked")
  private static void writeValue(StringBuilder out, Object value) {
    if (value == null) {
      out.append("null");
    } else if (value instanceof String) {
      writeString(out, (String) value);
    } else if (value instanceof Boolean) {
      out.append(value);
    } else if (value instanceof Number) {
      Number number = (Number) value;
      if (number instanceof Double || number instanceof Float) {
        double d = number.doubleValue();
        if (Double.isNaN(d) || Double.isInfinite(d)) {
          throw new IllegalArgumentException("JSON cannot represent non-finite number: " + number);
        }
      }
      out.append(number);
    } else if (value instanceof Map) {
      out.append('{');
      boolean first = true;
      for (Map.Entry<String, Object> entry : ((Map<String, Object>) value).entrySet()) {
        if (!first) {
          out.append(',');
        }
        first = false;
        writeString(out, entry.getKey());
        out.append(':');
        writeValue(out, entry.getValue());
      }
      out.append('}');
    } else if (value instanceof Iterable) {
      out.append('[');
      boolean first = true;
      for (Object item : (Iterable<Object>) value) {
        if (!first) {
          out.append(',');
        }
        first = false;
        writeValue(out, item);
      }
      out.append(']');
    } else {
      writeString(out, value.toString());
    }
  }

  private static void writeString(StringBuilder out, String value) {
    out.append('"');
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      switch (ch) {
        case '"':
          out.append("\\\"");
          break;
        case '\\':
          out.append("\\\\");
          break;
        case '\b':
          out.append("\\b");
          break;
        case '\f':
          out.append("\\f");
          break;
        case '\n':
          out.append("\\n");
          break;
        case '\r':
          out.append("\\r");
          break;
        case '\t':
          out.append("\\t");
          break;
        default:
          if (ch < 0x20) {
            out.append("\\u");
            String hex = Integer.toHexString(ch);
            for (int pad = hex.length(); pad < 4; pad++) {
              out.append('0');
            }
            out.append(hex);
          } else {
            out.append(ch);
          }
      }
    }
    out.append('"');
  }
}
