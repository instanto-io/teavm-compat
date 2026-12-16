package io.instanto.gwtrpc.fixture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import io.instanto.gwtrpc.GwtRpcClient;
import io.instanto.gwtrpc.RpcTransport;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Exercises a policy file captured from a real deployed GWT 2.8 application against a real GWT
 * 2.13.1 {@code RemoteServiceServlet} and against the generated server. This is the closest proof
 * that client and server are wire compatible without running the original WAR.
 */
class RealRstPolicyIntegrationTest {

  private static final String SERVICE = "eurocontrol.ians.elearning.rstweb.client.ReplayService";

  @ParameterizedTest
  @ValueSource(strings = {FixtureServers.STOCK, FixtureServers.GENERATED})
  void callsServiceWithRealDeployedPolicy(String implementation) {
    String policyText = FixtureServers.rstPolicyText();
    SerializationPolicy policy = SerializationPolicyLoader.parse(policyText);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    GwtRpcClient client =
        new GwtRpcClient(
            FixtureServers.moduleBase(implementation),
            FixtureServers.RST_STRONG_NAME,
            "0D7E3EE541C7A36FB15029BCE44D6467",
            policy,
            registry,
            httpTransport());

    SerializationStreamWriter request = client.newRequest();
    request.beginCall(SERVICE, "getReplays");

    SerializationStreamReader response = client.invoke("Replays", request);
    String[] replays = (String[]) response.readObject();
    assertArrayEquals(new String[] {"/scenarios/one.xml", "/scenarios/two.xml"}, replays);
  }

  private static RpcTransport httpTransport() {
    HttpClient http = HttpClient.newHttpClient();
    return request -> {
      HttpRequest.Builder builder =
          HttpRequest.newBuilder(URI.create(request.url()))
              .POST(HttpRequest.BodyPublishers.ofString(request.body(), StandardCharsets.UTF_8));
      for (var header : request.headers().entrySet()) {
        builder.header(header.getKey(), header.getValue());
      }
      HttpResponse<String> response =
          http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() != 200) {
        throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
      }
      return response.body();
    };
  }
}
