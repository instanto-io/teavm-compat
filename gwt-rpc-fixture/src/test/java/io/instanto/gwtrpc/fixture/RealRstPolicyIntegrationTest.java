package io.instanto.gwtrpc.fixture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import eurocontrol.ians.elearning.rstweb.server.ReplayServiceImpl;
import io.instanto.gwtrpc.GwtRpcClient;
import io.instanto.gwtrpc.RpcTransport;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Exercises a policy file captured from a real deployed GWT 2.8 application against a real GWT
 * 2.13.1 {@code RemoteServiceServlet}. This is the closest proof that the client is wire compatible
 * without running the original WAR.
 */
class RealRstPolicyIntegrationTest {

  private static final String STRONG_NAME = "196878C08D549E7E3070984AB75A9DFE";
  private static final String SERVICE = "eurocontrol.ians.elearning.rstweb.client.ReplayService";

  private static Server server;
  private static GwtRpcClient client;

  @BeforeAll
  static void startServer() throws Exception {
    String policyText = resource("/real/" + STRONG_NAME + ".gwt.rpc");
    com.google.gwt.user.server.rpc.SerializationPolicy serverPolicy =
        TestPolicies.loadServerPolicy(policyText);

    server = new Server(0);
    ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    context.setContextPath("/");
    context.addServlet(new ServletHolder(new ReplayServiceImpl(serverPolicy)), "/app/Replays");
    server.setHandler(context);
    server.start();

    int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    String base = "http://127.0.0.1:" + port + "/app/";

    SerializationPolicy policy = SerializationPolicyLoader.parse(policyText);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    client =
        new GwtRpcClient(
            base,
            STRONG_NAME,
            "0D7E3EE541C7A36FB15029BCE44D6467",
            policy,
            registry,
            httpTransport());
  }

  @AfterAll
  static void stopServer() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @Test
  void callsServiceWithRealDeployedPolicy() {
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

  private static String resource(String path) throws IOException {
    try (InputStream input = RealRstPolicyIntegrationTest.class.getResourceAsStream(path)) {
      if (input == null) {
        throw new IOException("Missing test resource " + path);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
