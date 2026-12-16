package io.instanto.gwtrpc.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

/**
 * Sends the same request bytes to GWT's stock {@code RemoteServiceServlet} and to the generated
 * {@code GwtRpcServlet} and requires the same answer: status, content type, content encoding and
 * body, byte for byte. The stock servlet is the specification; any difference here is a bug in the
 * generated server.
 *
 * <p>With {@code -Dgwtrpc.recordStock=<directory>} the stock answers are also written out for other
 * hosts to replay; see {@link StockRecording}.
 */
class ServerParityTest {

  private static final String SERVICE = "io.instanto.gwtrpc.fixture.EchoService";
  private static final String PERMUTATION = "FIXTUREPERMUTATION000000000000000";
  private static final String STRING = "java.lang.String";
  private static final String LIST = "java.util.List";

  private static final HttpClient HTTP = HttpClient.newHttpClient();

  @BeforeEach
  void name(TestInfo info) {
    StockRecording.test(info.getTestMethod().map(method -> method.getName()).orElse("?"));
  }

  @AfterAll
  static void writeRecording() {
    StockRecording.write();
  }

  // ---------------------------------------------------------------------
  // Successful calls
  // ---------------------------------------------------------------------

  @Test
  void stringReturn() {
    assertSame("echo", call("hello", out -> out.writeString("Ada"), STRING));
  }

  @Test
  void stringsThatNeedEscaping() {
    String awkward =
        "<a href='x'>&amp; \"q\" \\ | \u0000 \u0001 \u007f ­     é 中" + " 😀 ‑ ﻿  tab\t cr\r lf\n";
    assertSame("echo", call("hello", out -> out.writeString(awkward), STRING));
  }

  @Test
  void stringLongerThanOneNode() {
    StringBuilder value = new StringBuilder();
    for (int i = 0; i < 70_000; i++) {
      value.append(i % 7 == 0 ? '<' : (char) ('a' + i % 26));
    }
    String longValue = value.toString();
    assertSame("echo", call("hello", out -> out.writeString(longValue), STRING));
  }

  @Test
  void arrayAndObjectReturns() {
    assertSame("echo", call("names", out -> {}));
    assertSame(
        "echo",
        call(
            "reverse",
            out -> out.writeObject(new ArrayList<>(Arrays.asList("a", "b", "a", null))),
            LIST));
    assertSame(
        "echo",
        call(
            "counts", out -> out.writeObject(new ArrayList<>(Arrays.asList("x", "y", "x"))), LIST));
  }

  @Test
  void payloadLongerThanOneArrayLiteral() {
    List<String> values = new ArrayList<>();
    for (int i = 0; i < 40_000; i++) {
      values.add("v" + (i % 1000));
    }
    assertSame("echo", call("reverse", out -> out.writeObject(new ArrayList<>(values)), LIST));
  }

  @Test
  void dtoGraphWithEnumsDatesCyclesAndArrays() {
    EchoResult value = new EchoResult();
    EchoResult child = new EchoResult();
    child.count = 2;
    child.children = new EchoResult[] {value};
    value.children = new EchoResult[] {child};
    value.count = 7;
    value.created = new Date(1_700_000_000_123L);
    value.kind = EchoKind.GAMMA;
    value.kinds = new EchoKind[] {EchoKind.ALPHA, null, EchoKind.BETA};
    value.message = "graph";
    value.notes = new ArrayList<>(Arrays.asList("n1", "n2"));
    value.numbers = new Integer[] {Integer.MIN_VALUE, null, 3};
    value.tags = new String[] {"t", null};
    assertSame(
        "echo",
        call("echo", out -> out.writeObject(value), "io.instanto.gwtrpc.fixture.EchoResult"));
  }

  @Test
  void genericDtoAndEnum() {
    Box<String> box = new Box<>();
    box.label = "l";
    box.value = "v";
    box.values = new ArrayList<>(Arrays.asList("a", "b"));
    assertSame("echo", call("box", out -> out.writeObject(box), "io.instanto.gwtrpc.fixture.Box"));
    assertSame(
        "echo",
        call(
            "next", out -> out.writeObject(EchoKind.GAMMA), "io.instanto.gwtrpc.fixture.EchoKind"));
  }

  @Test
  void primitives() {
    assertSame(
        "echo",
        call(
            "add",
            out -> {
              out.writeInt(-5);
              out.writeInt(Integer.MAX_VALUE);
            },
            "I",
            "I"));
    assertSame(
        "echo",
        call(
            "mix",
            out -> {
              out.writeBoolean(true);
              out.writeByte((byte) -128);
              out.writeChar('€');
              out.writeShort((short) -32768);
              out.writeInt(123_456);
              out.writeLong(Long.MIN_VALUE + 1);
              out.writeFloat(1.25f);
              out.writeDouble(-0.0);
            },
            "Z",
            "B",
            "C",
            "S",
            "I",
            "J",
            "F",
            "D"));
    for (long value : new long[] {0, 1, -1, Long.MAX_VALUE / 2, Long.MIN_VALUE / 2, 1L << 40}) {
      assertSame("echo", call("twice", out -> out.writeLong(value), "J"));
    }
    double[][] divisions = {{1, 3}, {1, 0}, {-1, 0}, {0, 0}, {1e300, 1e-10}, {5, 2}};
    for (double[] division : divisions) {
      assertSame(
          "echo",
          call(
              "divide",
              out -> {
                out.writeDouble(division[0]);
                out.writeDouble(division[1]);
              },
              "D",
              "D"));
    }
  }

  @Test
  void voidReturn() {
    assertSame("echo", call("touch", out -> out.writeString("x"), STRING));
  }

  @Test
  void gzipForClientsThatAcceptIt() {
    String body = call("names", out -> {});
    Map<String, String> headers = new LinkedHashMap<>();
    headers.put("Accept-Encoding", "gzip, deflate");
    Answer stock = post("echo", FixtureServers.STOCK, body, headers);
    Answer generated = post("echo", FixtureServers.GENERATED, body, headers);
    assertEquals(stock, generated);

    List<String> large = new ArrayList<>();
    for (int i = 0; i < 300; i++) {
      large.add("value " + i);
    }
    body = call("reverse", out -> out.writeObject(new ArrayList<>(large)), LIST);
    stock = post("echo", FixtureServers.STOCK, body, headers);
    generated = post("echo", FixtureServers.GENERATED, body, headers);
    assertEquals("gzip", stock.encoding);
    assertEquals(stock, generated);
  }

  // ---------------------------------------------------------------------
  // Failures
  // ---------------------------------------------------------------------

  @Test
  void declaredException() {
    assertSame("echo", call("fail", out -> out.writeString("nope"), STRING));
  }

  @Test
  void undeclaredExceptionIsHidden() {
    Answer answer = assertSame("echo", call("boom", out -> out.writeString("secret"), STRING));
    assertEquals(500, answer.status);
  }

  @Test
  void missingPermutationHeader() {
    String body = call("hello", out -> out.writeString("Ada"), STRING);
    Map<String, String> headers = new LinkedHashMap<>();
    headers.put("X-GWT-Permutation", null);
    Answer stock = post("echo", FixtureServers.STOCK, body, headers);
    assertEquals(500, stock.status);
    assertEquals(stock, post("echo", FixtureServers.GENERATED, body, headers));
  }

  @Test
  void wrongContentType() {
    String body = call("hello", out -> out.writeString("Ada"), STRING);
    Map<String, String> headers = new LinkedHashMap<>();
    headers.put("Content-Type", "text/plain; charset=utf-8");
    Answer stock = post("echo", FixtureServers.STOCK, body, headers);
    assertEquals(500, stock.status);
    assertEquals(stock, post("echo", FixtureServers.GENERATED, body, headers));
  }

  @Test
  void unsupportedVersion() {
    Answer answer = assertSame("echo", "9|0|1|x|1|");
    assertTrue(answer.body.startsWith("//EX"), answer.body);
    assertSame("echo", "no separators at all");
  }

  @Test
  void unknownFlags() {
    String body = call("hello", out -> out.writeString("Ada"), STRING);
    assertSame("echo", body.replaceFirst("^7\\|0\\|", "7|4|"));
  }

  @Test
  void unknownMethod() {
    Answer answer = assertSame("echo", call("nope", out -> out.writeInt(1), "I"));
    assertTrue(answer.body.contains("Could not locate requested method"), answer.body);
    assertSame("echo", call("hello", out -> out.writeInt(1), "I"));
  }

  @Test
  void invalidStrongName() {
    String body = call("hello", out -> out.writeString("Ada"), STRING);
    assertSame("echo", body.replace(FixtureServers.FIXTURE_STRONG_NAME, "../../etc/passwd"));
  }

  @Test
  void wrongTypeSignature() {
    String body =
        call(
            "echo",
            out -> out.writeObject(new EchoResult()),
            "io.instanto.gwtrpc.fixture.EchoResult");
    SerializationPolicy policy = SerializationPolicyLoader.parse(TestPolicies.fixturePolicyText());
    String signature = policy.encodedTypeSignature("io.instanto.gwtrpc.fixture.EchoResult");
    Answer answer =
        assertSame("echo", body.replace(signature, "io.instanto.gwtrpc.fixture.EchoResult/123"));
    assertTrue(answer.body.contains("Invalid type signature"), answer.body);
  }

  @Test
  void typeTheServerMayNotDeserialize() {
    String body =
        call("reverse", out -> out.writeObject(new ArrayList<>(Arrays.asList("a"))), LIST);
    Answer answer = assertSame("restricted", body);
    assertTrue(answer.body.contains("java.util.ArrayList"), answer.body);
  }

  @Test
  void parameterOfTheWrongType() {
    // A String where the method declares a List.
    assertSame(
        "echo", call("reverse", out -> out.writeObject("not a list"), LIST), /* sameBody= */ false);
  }

  @Test
  void unknownServiceInterface() {
    String body = call("hello", out -> out.writeString("Ada"), STRING);
    Answer answer =
        assertSame(
            "echo",
            body.replace(SERVICE, "io.instanto.gwtrpc.fixture.Missing"),
            /* sameBody= */ false);
    assertTrue(answer.body.startsWith("//EX"), answer.body);
    assertTrue(answer.body.contains("IncompatibleRemoteServiceException"), answer.body);
  }

  // ---------------------------------------------------------------------
  // Plumbing
  // ---------------------------------------------------------------------

  /** Encodes a call to {@link EchoService} with the TeaVM client's writer. */
  private static String call(
      String method, Consumer<SerializationStreamWriter> arguments, String... parameterTypes) {
    SerializationPolicy policy = SerializationPolicyLoader.parse(TestPolicies.fixturePolicyText());
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    EchoService_GwtRpcSerializers.register(registry);
    SerializationStreamWriter out = new SerializationStreamWriter(policy, registry);
    out.prepareToWrite("http://client.example/app/", FixtureServers.FIXTURE_STRONG_NAME);
    out.beginCall(SERVICE, method, parameterTypes);
    arguments.accept(out);
    return out.finish();
  }

  private static Answer assertSame(String path, String body) {
    return assertSame(path, body, true);
  }

  /**
   * Posts {@code body} to both servers. Status, content type and encoding must always match; the
   * body must match exactly unless {@code sameBody} is false, for errors whose message names the
   * implementation class.
   */
  private static Answer assertSame(String path, String body, boolean sameBody) {
    Answer stock = post(path, FixtureServers.STOCK, body, Map.of());
    Answer generated = post(path, FixtureServers.GENERATED, body, Map.of());
    if (sameBody) {
      assertEquals(stock, generated);
    } else {
      StockRecording.looseBody();
      assertEquals(stock.status, generated.status, generated.body);
      assertEquals(stock.contentType, generated.contentType);
      assertEquals(
          stock.body.substring(0, Math.min(4, stock.body.length())),
          generated.body.substring(0, Math.min(4, generated.body.length())),
          "stock: " + stock.body + "\ngenerated: " + generated.body);
    }
    return generated;
  }

  private static Answer post(
      String path, String implementation, String body, Map<String, String> overrides) {
    Map<String, String> headers = new LinkedHashMap<>();
    headers.put("Content-Type", "text/x-gwt-rpc; charset=UTF-8");
    headers.put("X-GWT-Permutation", PERMUTATION);
    headers.put("X-GWT-Module-Base", "http://client.example/app/");
    headers.putAll(overrides);

    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(FixtureServers.moduleBase(implementation) + path))
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
    headers.forEach(
        (name, value) -> {
          if (value != null) {
            request.header(name, value);
          }
        });
    try {
      HttpResponse<byte[]> response =
          HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
      String encoding = response.headers().firstValue("Content-Encoding").orElse(null);
      byte[] bytes = response.body();
      if ("gzip".equals(encoding)) {
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
          bytes = gzip.readAllBytes();
        }
      }
      Answer answer =
          new Answer(
              response.statusCode(),
              response.headers().firstValue("Content-Type").orElse(null),
              encoding,
              response.headers().firstValue("Content-Disposition").orElse(null),
              new String(bytes, StandardCharsets.UTF_8));
      if (FixtureServers.STOCK.equals(implementation)) {
        Map<String, String> sent = new LinkedHashMap<>();
        headers.forEach(
            (name, value) -> {
              if (value != null) {
                sent.put(name, value);
              }
            });
        StockRecording.record(
            path,
            sent,
            body,
            answer.status,
            answer.contentType,
            answer.encoding,
            answer.disposition,
            answer.body);
      }
      return answer;
    } catch (IOException e) {
      throw new IllegalStateException(e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(e);
    }
  }

  private static final class Answer {
    final int status;
    final String contentType;
    final String encoding;
    final String disposition;
    final String body;

    Answer(int status, String contentType, String encoding, String disposition, String body) {
      this.status = status;
      this.contentType = normalize(status, contentType);
      this.encoding = encoding;
      this.disposition = disposition;
      this.body = body;
    }

    /**
     * Lower-cases the content type. For the plain-text 500 answer only the media type counts: the
     * Servlet 6.1 container adds its default charset to a bare {@code text/plain}, the javax one
     * does not, and GWT clients never read that body.
     */
    private static String normalize(int status, String contentType) {
      if (contentType == null) {
        return null;
      }
      String normalized = contentType.toLowerCase(java.util.Locale.ROOT);
      if (status != 200 && normalized.indexOf(';') >= 0) {
        normalized = normalized.substring(0, normalized.indexOf(';')).trim();
      }
      return normalized;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Answer)) {
        return false;
      }
      Answer that = (Answer) other;
      return status == that.status
          && java.util.Objects.equals(contentType, that.contentType)
          && java.util.Objects.equals(encoding, that.encoding)
          && java.util.Objects.equals(disposition, that.disposition)
          && body.equals(that.body);
    }

    @Override
    public int hashCode() {
      return java.util.Objects.hash(status, contentType, encoding, disposition, body);
    }

    @Override
    public String toString() {
      String preview = body.length() > 600 ? body.substring(0, 600) + "..." : body;
      return status
          + " "
          + contentType
          + " encoding="
          + encoding
          + " disposition="
          + disposition
          + "\n"
          + preview;
    }
  }
}
