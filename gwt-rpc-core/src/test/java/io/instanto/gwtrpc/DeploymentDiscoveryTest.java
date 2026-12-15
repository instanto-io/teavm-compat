package io.instanto.gwtrpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.instanto.gwtrpc.discovery.GwtRpcDeployment;
import io.instanto.gwtrpc.discovery.GwtRpcDeploymentDiscovery;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DeploymentDiscoveryTest {

  @Test
  void resolvesModuleBasePermutationPolicyAndDeployment() throws IOException {
    String base = "http://host/app/";
    String permutation = "0D7E3EE541C7A36FB15029BCE44D6467";
    String policyName = "196878C08D549E7E3070984AB75A9DFE";

    Map<String, String> files = new HashMap<>();
    files.put(base + permutation + ".cache.js", resource("/gwt/rstweb-proxies.js"));
    files.put(base + policyName + ".gwt.rpc", resource("/real/" + policyName + ".gwt.rpc"));

    GwtRpcDeploymentDiscovery.TextFetcher fetcher =
        (url, callback) -> {
          String body = files.get(url);
          if (body == null) {
            callback.onFailure(new IOException("404 " + url));
          } else {
            callback.onSuccess(body);
          }
        };

    GwtRpcDeployment[] result = new GwtRpcDeployment[1];
    Throwable[] failure = new Throwable[1];
    GwtRpcDeploymentDiscovery.discover(
        base,
        permutation,
        "Replays",
        fetcher,
        new RpcCallback<>() {
          @Override
          public void onSuccess(GwtRpcDeployment value) {
            result[0] = value;
          }

          @Override
          public void onFailure(Throwable t) {
            failure[0] = t;
          }
        });

    assertNull(failure[0]);
    assertNotNull(result[0]);
    assertEquals(base, result[0].moduleBaseUrl());
    assertEquals(permutation, result[0].permutationStrongName());
    assertEquals(policyName, result[0].policyStrongName());
    assertEquals(
        "java.lang.String/2004016611", result[0].policy().encodedTypeSignature("java.lang.String"));
    assertEquals(policyName, result[0].endpoint().strongName());
    assertEquals(permutation, result[0].endpoint().permutationStrongName());
  }

  private static String resource(String path) throws IOException {
    try (InputStream input = DeploymentDiscoveryTest.class.getResourceAsStream(path)) {
      if (input == null) {
        throw new IOException("Missing test resource " + path);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
