package io.instanto.gwtrpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.ResponsePayload;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import org.junit.jupiter.api.Test;

class StreamCodecTest {

  private static final String POLICY =
      "@FinalFields, false\n"
          + "java.lang.String, true, true, true, true, java.lang.String/2004016611, 2004016611\n";

  @Test
  void writesNoArgumentRequestHeaderAndStringTable() {
    SerializationStreamWriter writer = newWriter();
    writer.beginCall("com.example.EchoService", "hello");

    assertEquals(
        "7|0|4|http://host/app/|ABC|com.example.EchoService|hello|1|2|3|4|0|", writer.finish());
  }

  @Test
  void writesParameterTypeNamesBeforeValues() {
    SerializationStreamWriter writer = newWriter();
    writer.beginCall("com.example.EchoService", "hello", "java.lang.String");
    writer.writeString("Ada");

    assertEquals(
        "7|0|6|http://host/app/|ABC|com.example.EchoService|hello|java.lang.String|Ada"
            + "|1|2|3|4|1|5|6|",
        writer.finish());
  }

  @Test
  void quotesSeparatorsAndNonAscii() {
    assertEquals(
        "a\\!b\\\\c\\0d\\u00E9", SerializationStreamWriter.quoteString("a|b\\c\u0000d\u00e9"));
  }

  @Test
  void roundTripsLongBase64() {
    long[] values = {0L, 1L, -1L, 42L, Long.MIN_VALUE, Long.MAX_VALUE, 1_700_000_000_000L};
    for (long value : values) {
      String encoded = SerializationStreamWriter.longToBase64(value);
      assertEquals(
          value,
          SerializationStreamReader.longFromBase64(encoded),
          "long " + value + " encoded as " + encoded);
    }
  }

  @Test
  void readsVersionSevenStringResponse() {
    SerializationStreamReader reader = reader("//OK[1,[\"hello\"],0,7]");
    assertEquals(7, reader.payload().version());
    assertEquals("hello", reader.readString());
  }

  @Test
  void readsVersionEightQuotedDouble() {
    SerializationStreamReader reader = reader("//OK[\"NaN\",[\"x\"],0,8]");
    assertTrue(Double.isNaN(reader.readDouble()));
  }

  @Test
  void rejectsTrailingGarbageAndMalformedEnvelopes() {
    assertThrows(
        SerializationException.class, () -> ResponsePayload.parse("//OK[1,[\"x\"],0,7] trailing"));
    assertThrows(SerializationException.class, () -> ResponsePayload.parse("//OK[1,0,7]"));
    assertThrows(
        SerializationException.class, () -> ResponsePayload.parse("//OK[[\"a\"],[\"b\"],0,7]"));
    assertThrows(SerializationException.class, () -> ResponsePayload.parse("//OK[0,7]"));
  }

  @Test
  void decodesStandardExceptionWithDefaultRegistry() {
    String policyText =
        POLICY
            + "java.lang.IllegalStateException, true, true, true, true,"
            + " java.lang.IllegalStateException/12345, 12345\n";
    SerializationPolicy policy = SerializationPolicyLoader.parse(policyText);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    GwtRpcEndpoint endpoint =
        new GwtRpcEndpoint("http://host/app/", "ABC", "PERM", policy, registry);
    RpcRemoteException failure =
        assertThrows(
            RpcRemoteException.class,
            () ->
                endpoint.decode(
                    "//EX[3,1,[\"java.lang.IllegalStateException/12345\",\"junk\",\"boom\"],0,7]"));
    assertInstanceOf(IllegalStateException.class, failure.value());
    assertEquals("boom", ((IllegalStateException) failure.value()).getMessage());
  }

  @Test
  void policyExcludedTypeIsNotResolvedByTypeNameFallback() {
    SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    assertNull(registry.serializerForTypeSignature("java.lang.Integer/99999"));
    assertNull(policy.forTypeSignature("java.lang.String/99999"));
  }

  @Test
  void serviceUrlResolvesLikeABrowser() {
    SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
    GwtRpcEndpoint endpoint =
        new GwtRpcEndpoint(
            "http://host/app/", "ABC", "PERM", policy, SerializationRegistry.standard(policy));
    assertEquals("http://host/app/echo", endpoint.serviceUrl("echo"));
    assertEquals("http://host/app/sub/echo", endpoint.serviceUrl("sub/echo"));
    assertEquals("http://host/echo", endpoint.serviceUrl("/echo"));
    assertEquals("http://host/other/echo", endpoint.serviceUrl("../other/echo"));
    assertEquals("https://elsewhere/x", endpoint.serviceUrl("https://elsewhere/x"));
  }

  private static SerializationStreamWriter newWriter() {
    SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    SerializationStreamWriter writer = new SerializationStreamWriter(policy, registry);
    writer.prepareToWrite("http://host/app/", "ABC");
    return writer;
  }

  private static SerializationStreamReader reader(String response) {
    SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    return new SerializationStreamReader(ResponsePayload.parse(response), registry);
  }
}
