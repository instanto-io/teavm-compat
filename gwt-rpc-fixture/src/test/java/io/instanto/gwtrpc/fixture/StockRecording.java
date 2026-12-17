package io.instanto.gwtrpc.fixture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Optionally writes what {@link ServerParityTest} sends to GWT's stock servlet and what that
 * servlet answers, so another host of the generated server can be checked against the same answers
 * without a JVM. Off unless {@code -Dgwtrpc.recordStock=<directory>} is set; the directory then
 * receives {@code cases.json} and the two policies the cases need, {@code echo.gwt.rpc} and {@code
 * restricted.gwt.rpc} (both for strong name {@link FixtureServers#FIXTURE_STRONG_NAME}).
 *
 * <p>sarto-edge's {@code examples/gwt-rpc-spike-worker} replays these cases against the server
 * compiled with TeaVM.
 */
final class StockRecording {

  private static final String PROPERTY = "gwtrpc.recordStock";
  private static final List<Map<String, Object>> CASES = new ArrayList<>();
  private static String test;

  private StockRecording() {}

  static boolean enabled() {
    return System.getProperty(PROPERTY) != null;
  }

  static synchronized void test(String name) {
    test = name;
  }

  static synchronized void record(
      String path,
      Map<String, String> headers,
      String body,
      int status,
      String contentType,
      String encoding,
      String disposition,
      String answer) {
    if (!enabled()) {
      return;
    }
    Map<String, Object> entry = new LinkedHashMap<>();
    entry.put("test", test);
    entry.put("path", path);
    entry.put("headers", headers);
    entry.put("body", body);
    entry.put("sameBody", Boolean.TRUE);
    entry.put("status", status);
    entry.put("contentType", contentType);
    entry.put("encoding", encoding);
    entry.put("disposition", disposition);
    entry.put("answer", answer);
    CASES.add(entry);
  }

  /** The last recorded answer's body names the implementation; only its first bytes must match. */
  static synchronized void looseBody() {
    if (enabled() && !CASES.isEmpty()) {
      CASES.get(CASES.size() - 1).put("sameBody", Boolean.FALSE);
    }
  }

  static synchronized void write() {
    if (!enabled()) {
      return;
    }
    Path directory = Path.of(System.getProperty(PROPERTY));
    try {
      Files.createDirectories(directory);
      StringBuilder json = new StringBuilder("[\n");
      for (int i = 0; i < CASES.size(); i++) {
        json.append("  ");
        appendJson(json, CASES.get(i));
        json.append(i + 1 < CASES.size() ? ",\n" : "\n");
      }
      json.append("]\n");
      Files.writeString(directory.resolve("cases.json"), json, StandardCharsets.UTF_8);
      Files.writeString(
          directory.resolve("echo.gwt.rpc"),
          TestPolicies.fixturePolicyText(),
          StandardCharsets.UTF_8);
      Files.writeString(
          directory.resolve("restricted.gwt.rpc"),
          TestPolicies.restrictedPolicyText(),
          StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void appendJson(StringBuilder out, Object value) {
    if (value == null) {
      out.append("null");
    } else if (value instanceof Map<?, ?> map) {
      out.append('{');
      boolean first = true;
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        if (!first) {
          out.append(", ");
        }
        first = false;
        appendJson(out, String.valueOf(entry.getKey()));
        out.append(": ");
        appendJson(out, entry.getValue());
      }
      out.append('}');
    } else if (value instanceof Number || value instanceof Boolean) {
      out.append(value);
    } else {
      String text = value.toString();
      out.append('"');
      for (int i = 0; i < text.length(); i++) {
        char c = text.charAt(i);
        switch (c) {
          case '"' -> out.append("\\\"");
          case '\\' -> out.append("\\\\");
          case '\n' -> out.append("\\n");
          case '\r' -> out.append("\\r");
          case '\t' -> out.append("\\t");
          default -> {
            if (c < 0x20 || c == 0x2028 || c == 0x2029 || Character.isSurrogate(c)) {
              out.append(String.format("\\u%04x", (int) c));
            } else {
              out.append(c);
            }
          }
        }
      }
      out.append('"');
    }
  }
}
