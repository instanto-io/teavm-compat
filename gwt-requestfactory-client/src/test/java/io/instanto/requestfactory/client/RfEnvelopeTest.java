package io.instanto.requestfactory.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RfEnvelopeTest {

  @Test
  void writesScalarInvocation() {
    RfRequest request =
        new RfRequest("com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory");
    request.invoke("hello", "Ada");
    assertEquals(
        "{\"F\":\"com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory\","
            + "\"I\":[{\"O\":\"hello\",\"P\":[\"Ada\"]}]}",
        request.toJson());
  }

  @Test
  void parsesSuccessfulResponse() {
    RfResponse response = RfResponse.parse("{\"I\":[\"hello Ada\"],\"S\":[true]}");
    assertFalse(response.hasGeneralFailure());
    assertEquals("hello Ada", response.result(0));
    assertTrue(response.success(0));
  }

  @Test
  void parsesGeneralFailure() {
    RfResponse response =
        RfResponse.parse("{\"F\":{\"M\":\"boom\",\"X\":\"java.lang.RuntimeException\"}}");
    assertTrue(response.hasGeneralFailure());
    assertEquals("boom", response.failureMessage());
    assertNull(response.result(0));
  }
}
