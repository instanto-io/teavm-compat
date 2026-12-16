package io.instanto.gwtrpc.requestfactory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.web.bindery.requestfactory.server.DefaultExceptionHandler;
import com.google.web.bindery.requestfactory.server.RequestFactoryServlet;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jetty.ee8.servlet.ServletContextHandler;
import org.eclipse.jetty.ee8.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * First RequestFactory wire probe: a hand-built standard-dialect {@code RequestMessage} is accepted
 * by the stock servlet and a scalar result comes back in {@code ResponseMessage}.
 *
 * <p>This deliberately uses plain operation names and a custom service layer decorator. Production
 * traffic uses hashed operation keys and the generated deobfuscator; entity proxies and write
 * operations are not covered yet.
 */
class RequestFactoryEnvelopeTest {

  private static final Pattern STRING_RESULT =
      Pattern.compile("\"I\"\\s*:\\s*\\[\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
  private static final Pattern NUMBER_RESULT = Pattern.compile("\"I\"\\s*:\\s*\\[\\s*(-?\\d+)");

  private static Server server;
  private static URI endpoint;
  private static HttpClient http;

  @BeforeAll
  static void startServer() throws Exception {
    RequestFactoryServlet servlet =
        new RequestFactoryServlet(new DefaultExceptionHandler(), new PlainOperationServiceLayer());

    server = new Server(0);
    ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    context.setContextPath("/");
    context.addServlet(new ServletHolder(servlet), "/app/gwtRequest");
    server.setHandler(context.get());
    server.start();

    int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    endpoint = URI.create("http://127.0.0.1:" + port + "/app/gwtRequest");
    http = HttpClient.newHttpClient();
  }

  @AfterAll
  static void stopServer() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @Test
  void invokesStringServiceMethod() throws Exception {
    String body =
        "{\"F\":\""
            + EchoRequestFactory.class.getName()
            + "\","
            + "\"I\":[{\"O\":\"hello\",\"P\":[\"Ada\"]}]}";

    String response = post(body);

    assertFalse(response.contains("\"F\":{"), response);
    Matcher matcher = STRING_RESULT.matcher(response);
    assertTrue(matcher.find(), response);
    assertEquals("hello Ada", matcher.group(1));
  }

  @Test
  void invokesPrimitiveServiceMethod() throws Exception {
    String body =
        "{\"F\":\""
            + EchoRequestFactory.class.getName()
            + "\","
            + "\"I\":[{\"O\":\"add\",\"P\":[20,22]}]}";

    String response = post(body);

    assertFalse(response.contains("\"F\":{"), response);
    Matcher matcher = NUMBER_RESULT.matcher(response);
    assertTrue(matcher.find(), response);
    assertEquals(42, Integer.parseInt(matcher.group(1)));
  }

  private static String post(String body) throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(endpoint)
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    HttpResponse<String> response =
        http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    assertEquals(200, response.statusCode(), response.body());
    return response.body();
  }
}
