package io.instanto.requestfactory.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.instanto.requestfactory.client.RfResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RfCodecTest {
  private final RfCodec codec = new RfCodec(new RfProxyRegistry());

  @Test
  void encodesLongsDatesAndEnumsLikeGwtValueCodex() {
    assertEquals("1700000000000", codec.encodeValue(new java.util.Date(1_700_000_000_000L)));
    assertEquals("9223372036854775807", codec.encodeValue(Long.MAX_VALUE));
    assertEquals(1, codec.encodeValue(Thread.State.RUNNABLE));
    assertEquals(Boolean.TRUE, codec.encodeValue(Boolean.TRUE));
  }

  @Test
  void missingProxyFactoryIsAnExplicitError() {
    Map<String, Object> reference = new LinkedHashMap<>();
    reference.put("T", "unknown.Token");
    reference.put("S", "1");
    IllegalStateException failure =
        assertThrows(
            IllegalStateException.class,
            () -> codec.decodeReference(reference, codec.decodeOperations(List.of())));
    assertTrue(failure.getMessage().contains("unknown.Token"));

    assertThrows(
        IllegalStateException.class,
        () -> codec.decodeReference(Map.of("S", "1"), codec.decodeOperations(List.of())));
  }

  @Test
  void decodesBatchResultsByIndex() {
    RfResponse response =
        RfResponse.parse(
            "{\"I\":[\"first\",{\"M\":\"boom\",\"X\":\"java.lang.RuntimeException\"},\"third\"],"
                + "\"S\":[true,false,true]}");
    assertEquals("first", response.result(0));
    assertEquals("third", response.result(2));
    assertTrue(response.success(0));
    assertFalse(response.success(1));
    assertInstanceOf(Map.class, response.result(1));
  }
}
