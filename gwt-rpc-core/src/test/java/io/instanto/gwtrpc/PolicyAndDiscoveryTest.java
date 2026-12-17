package io.instanto.gwtrpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.instanto.gwtrpc.discovery.StrongNameDiscovery;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.policy.TypePolicy;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class PolicyAndDiscoveryTest {

  @Test
  void parsesRealDeployedPolicy() throws IOException {
    String text = resource("/real/196878C08D549E7E3070984AB75A9DFE.gwt.rpc");
    SerializationPolicy policy = SerializationPolicyLoader.parse(text);

    assertEquals("java.lang.String/2004016611", policy.encodedTypeSignature("java.lang.String"));
    assertEquals(
        "[Ljava.lang.String;/2600011424", policy.encodedTypeSignature("[Ljava.lang.String;"));

    TypePolicy stringType = policy.forTypeSignature("java.lang.String/2004016611");
    assertNotNull(stringType);
    assertEquals("java.lang.String", stringType.typeName());

    TypePolicy service = policy.type("eurocontrol.ians.elearning.rstweb.client.ReplayService");
    assertNotNull(service);
    assertTrue(service.isServiceInterface());
    assertEquals("2600011424", policy.type("[Ljava.lang.String;").signature());
  }

  @Test
  void discoversStrongNamesFromRealCompiledProxies() throws IOException {
    String js = resource("/gwt/rstweb-proxies.js");

    assertEquals(
        "196878C08D549E7E3070984AB75A9DFE", StrongNameDiscovery.fromCompiledModule(js, "Replays"));
    assertEquals(
        "231687440DCA2458E11E091F9683155E",
        StrongNameDiscovery.fromCompiledModule(js, "Exercises"));
  }

  @Test
  void prefersTheAdjacentLiteralOverOtherNearbyHashes() {
    String js =
        "function a(){Cw.call(this,xe(),'Replays','AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA',_C)}"
            + "function b(){Cw.call(this,xe(),'Replays2','BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB',_C)}";
    assertEquals(
        "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA", StrongNameDiscovery.fromCompiledModule(js, "Replays"));
    assertEquals(
        "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB", StrongNameDiscovery.fromCompiledModule(js, "Replays2"));
  }

  @Test
  void reportsCandidatesWhenNoPathIsGiven() throws IOException {
    String js = resource("/gwt/rstweb-proxies.js");
    assertEquals(2, StrongNameDiscovery.candidates(js).size());
  }

  private static String resource(String path) throws IOException {
    try (InputStream input = PolicyAndDiscoveryTest.class.getResourceAsStream(path)) {
      if (input == null) {
        throw new IOException("Missing test resource " + path);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
