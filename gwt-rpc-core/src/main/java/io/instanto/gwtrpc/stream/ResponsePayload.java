package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.SerializationException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parsed envelope of a GWT-RPC response.
 *
 * <p>Version 7 responses are JavaScript array literals: {@code [payload..., [stringTable], flags,
 * version]}. Version 8 uses the same shape with JSON syntax. Values are kept as raw tokens so that
 * the reader can interpret longs, doubles and plain numbers exactly where the serializer expects
 * them.
 */
public final class ResponsePayload implements StreamPayload {

  public static final String OK_PREFIX = "//OK";
  public static final String EX_PREFIX = "//EX";

  private final boolean success;
  private final String raw;
  private final List<String> values;
  private final List<String> strings;
  private final int flags;
  private final int version;

  private ResponsePayload(
      boolean success,
      String raw,
      List<String> values,
      List<String> strings,
      int flags,
      int version) {
    this.success = success;
    this.raw = raw;
    this.values = Collections.unmodifiableList(values);
    this.strings = Collections.unmodifiableList(strings);
    this.flags = flags;
    this.version = version;
  }

  public static ResponsePayload parse(String responseBody) {
    if (responseBody == null) {
      throw new SerializationException("GWT-RPC response body is null");
    }
    String body = responseBody.trim();
    boolean success;
    int prefixLength;
    if (body.startsWith(OK_PREFIX)) {
      success = true;
      prefixLength = OK_PREFIX.length();
    } else if (body.startsWith(EX_PREFIX)) {
      success = false;
      prefixLength = EX_PREFIX.length();
    } else {
      throw new SerializationException("Not a GWT-RPC response: " + preview(body));
    }

    Parsed parsed = new Parser(body.substring(prefixLength)).parse();
    if (!parsed.tableSeen) {
      throw new SerializationException("GWT-RPC response has no string table: " + preview(body));
    }
    if (parsed.values.size() < 2) {
      throw new SerializationException("GWT-RPC response has no header: " + preview(body));
    }
    int headerIndex = parsed.values.size() - 2;
    int flags = parseInt(parsed.values.get(headerIndex), "flags");
    int version = parseInt(parsed.values.get(headerIndex + 1), "version");
    if (version < 5 || version > 8) {
      throw new SerializationException("Unsupported GWT-RPC response version " + version);
    }

    return new ResponsePayload(
        success,
        body,
        new ArrayList<>(parsed.values.subList(0, headerIndex)),
        parsed.strings,
        flags,
        version);
  }

  public boolean success() {
    return success;
  }

  public String raw() {
    return raw;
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

  private static int parseInt(String token, String what) {
    try {
      return Integer.parseInt(token);
    } catch (NumberFormatException e) {
      throw new SerializationException("Invalid GWT-RPC " + what + " token '" + token + "'", e);
    }
  }

  private static String preview(String body) {
    return body.length() <= 120 ? body : body.substring(0, 120) + "...";
  }

  private static final class Parsed {
    final List<String> values = new ArrayList<>();
    final List<String> strings = new ArrayList<>();
    boolean tableSeen;
  }

  /**
   * Small recursive-descent parser for the subset of JavaScript/JSON used by GWT-RPC responses. It
   * intentionally accepts both syntaxes because the response version is read from the payload
   * itself.
   */
  private static final class Parser {

    private final String body;
    private int index;

    Parser(String body) {
      this.body = body;
    }

    Parsed parse() {
      skipSpace();
      expect('[');
      index++;
      Parsed parsed = new Parsed();
      parseArrayElements(parsed);

      // Large value arrays may be split by the server into [..].concat([..]).
      skipSpace();
      while (body.startsWith(".concat(", index)) {
        index += ".concat(".length();
        skipSpace();
        expect('[');
        index++;
        parseArrayElements(parsed);
        skipSpace();
        expect(')');
        index++;
        skipSpace();
      }
      if (index != body.length()) {
        throw error("unexpected trailing content");
      }
      return parsed;
    }

    private void parseArrayElements(Parsed parsed) {
      while (true) {
        skipSpace();
        if (peek() == ']') {
          index++;
          return;
        }
        if (peek() == '[') {
          if (parsed.tableSeen) {
            throw error("more than one string table");
          }
          parsed.tableSeen = true;
          index++;
          List<String> table = new ArrayList<>();
          parseStringTableElements(table);
          parsed.strings.addAll(table);
        } else if (peek() == '"') {
          parsed.values.add(readString());
        } else {
          parsed.values.add(readLiteral());
        }

        skipSpace();
        char next = peek();
        if (next == ',') {
          index++;
        } else if (next == ']') {
          index++;
          return;
        } else {
          throw error("expected ',' or ']'");
        }
      }
    }

    private void parseStringTableElements(List<String> table) {
      while (true) {
        skipSpace();
        if (peek() == ']') {
          index++;
          return;
        }
        if (peek() == '[') {
          throw error("nested array inside the string table");
        }
        String value = peek() == '"' ? readString() : readLiteral();
        table.add(value);

        skipSpace();
        char next = peek();
        if (next == ',') {
          index++;
        } else if (next == ']') {
          index++;
          return;
        } else {
          throw error("expected ',' or ']'");
        }
      }
    }

    private String readString() {
      expect('"');
      index++;
      StringBuilder out = new StringBuilder();
      while (true) {
        if (index >= body.length()) {
          throw error("unterminated string");
        }
        char ch = body.charAt(index++);
        if (ch == '"') {
          return out.toString();
        }
        if (ch != '\\') {
          out.append(ch);
          continue;
        }
        if (index >= body.length()) {
          throw error("unterminated escape");
        }
        char escape = body.charAt(index++);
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
          case 'v':
            out.append('\u000b');
            break;
          case 'x':
            out.append((char) readHex(2));
            break;
          case 'u':
            out.append((char) readHex(4));
            break;
          case '\n':
            break;
          case '\r':
            if (index < body.length() && body.charAt(index) == '\n') {
              index++;
            }
            break;
          default:
            throw error("unsupported escape \\" + escape);
        }
      }
    }

    private int readHex(int digits) {
      if (index + digits > body.length()) {
        throw error("truncated hex escape");
      }
      int value = 0;
      for (int i = 0; i < digits; i++) {
        int digit = Character.digit(body.charAt(index++), 16);
        if (digit < 0) {
          throw error("invalid hex escape");
        }
        value = (value << 4) | digit;
      }
      return value;
    }

    private String readLiteral() {
      int from = index;
      while (index < body.length()) {
        char ch = body.charAt(index);
        if (ch == ',' || ch == ']' || Character.isWhitespace(ch)) {
          break;
        }
        index++;
      }
      String literal = body.substring(from, index);
      if (literal.isEmpty()) {
        throw error("expected a value");
      }
      return literal;
    }

    private void skipSpace() {
      while (index < body.length() && Character.isWhitespace(body.charAt(index))) {
        index++;
      }
    }

    private char peek() {
      if (index >= body.length()) {
        throw error("unexpected end of response");
      }
      return body.charAt(index);
    }

    private void expect(char expected) {
      char actual = peek();
      if (actual != expected) {
        throw error("expected '" + expected + "' but found '" + actual + "'");
      }
    }

    private SerializationException error(String message) {
      return new SerializationException(
          "Invalid GWT-RPC response at offset " + index + ": " + message);
    }
  }
}
