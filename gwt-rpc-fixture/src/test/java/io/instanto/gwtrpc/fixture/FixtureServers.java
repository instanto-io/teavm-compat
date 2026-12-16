package io.instanto.gwtrpc.fixture;

import eurocontrol.ians.elearning.rstweb.client.ReplayService;
import eurocontrol.ians.elearning.rstweb.client.ReplayService_GwtRpcDispatcher;
import eurocontrol.ians.elearning.rstweb.server.ReplayServiceImpl;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.server.SerializationPolicyProvider;
import io.instanto.gwtrpc.servlet.GwtRpcServlet;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;

/**
 * One Jetty 12 server for every fixture test, hosting the same services twice:
 *
 * <ul>
 *   <li>{@code /stock/app/...}: GWT's own {@code RemoteServiceServlet} (javax, ee8 environment),
 *       the reference implementation;
 *   <li>{@code /generated/app/...}: {@link GwtRpcServlet} over generated dispatchers (jakarta, ee11
 *       environment, Servlet 6.1).
 * </ul>
 *
 * <p>Both call the same service objects, so any difference a test sees is a protocol difference.
 */
public final class FixtureServers {

  public static final String STOCK = "stock";
  public static final String GENERATED = "generated";

  /** Strong name of the generated fixture policy. */
  public static final String FIXTURE_STRONG_NAME = "FIXTUREPOLICY0000000000000000000";

  /** Strong name of the policy captured from the deployed GWT 2.8 RSTWeb application. */
  public static final String RST_STRONG_NAME = "196878C08D549E7E3070984AB75A9DFE";

  private static Server server;
  private static String origin;

  private FixtureServers() {}

  /**
   * The module base URL of one implementation, such as {@code http://127.0.0.1:1234/stock/app/}.
   */
  public static synchronized String moduleBase(String implementation) {
    start();
    return origin + "/" + implementation + "/app/";
  }

  public static String fixturePolicyText() {
    return TestPolicies.fixturePolicyText();
  }

  public static String rstPolicyText() {
    return resource("/real/" + RST_STRONG_NAME + ".gwt.rpc");
  }

  private static void start() {
    if (server != null) {
      return;
    }
    try {
      String fixture = TestPolicies.fixturePolicyText();
      String restricted = TestPolicies.restrictedPolicyText();
      String rst = rstPolicyText();

      org.eclipse.jetty.ee8.servlet.ServletContextHandler stock =
          new org.eclipse.jetty.ee8.servlet.ServletContextHandler();
      stock.setContextPath("/" + STOCK);
      stock.addServlet(
          new org.eclipse.jetty.ee8.servlet.ServletHolder(
              new EchoServiceImpl(TestPolicies.loadServerPolicy(fixture))),
          "/app/echo");
      stock.addServlet(
          new org.eclipse.jetty.ee8.servlet.ServletHolder(
              new EchoServiceImpl(TestPolicies.loadServerPolicy(restricted))),
          "/app/restricted");
      stock.addServlet(
          new org.eclipse.jetty.ee8.servlet.ServletHolder(
              new ReplayServiceImpl(TestPolicies.loadServerPolicy(rst))),
          "/app/Replays");

      org.eclipse.jetty.ee11.servlet.ServletContextHandler generated =
          new org.eclipse.jetty.ee11.servlet.ServletContextHandler();
      generated.setContextPath("/" + GENERATED);
      generated.addServlet(
          new org.eclipse.jetty.ee11.servlet.ServletHolder(
              new GwtRpcServlet(
                  policies(Map.of(FIXTURE_STRONG_NAME, fixture)),
                  new EchoService_GwtRpcDispatcher(new EchoServiceBean()))),
          "/app/echo");
      generated.addServlet(
          new org.eclipse.jetty.ee11.servlet.ServletHolder(
              new GwtRpcServlet(
                  policies(Map.of(FIXTURE_STRONG_NAME, restricted)),
                  new EchoService_GwtRpcDispatcher(new EchoServiceBean()))),
          "/app/restricted");
      ReplayService replays = () -> new String[] {"/scenarios/one.xml", "/scenarios/two.xml"};
      generated.addServlet(
          new org.eclipse.jetty.ee11.servlet.ServletHolder(
              new GwtRpcServlet(
                  policies(Map.of(RST_STRONG_NAME, rst)),
                  new ReplayService_GwtRpcDispatcher(replays))),
          "/app/Replays");

      Server jetty = new Server(0);
      ContextHandlerCollection contexts = new ContextHandlerCollection();
      contexts.addHandler(stock.get());
      contexts.addHandler(generated);
      jetty.setHandler(contexts);
      jetty.start();
      Runtime.getRuntime()
          .addShutdownHook(
              new Thread(
                  () -> {
                    try {
                      jetty.stop();
                    } catch (Exception ignored) {
                      // JVM is exiting.
                    }
                  }));

      int port = ((ServerConnector) jetty.getConnectors()[0]).getLocalPort();
      origin = "http://127.0.0.1:" + port;
      server = jetty;
    } catch (Exception e) {
      throw new IllegalStateException("Could not start the fixture servers", e);
    }
  }

  private static SerializationPolicyProvider policies(Map<String, String> byStrongName) {
    Map<String, SerializationPolicy> parsed = new java.util.HashMap<>();
    byStrongName.forEach((name, text) -> parsed.put(name, SerializationPolicyLoader.parse(text)));
    return (moduleBaseUrl, strongName) -> parsed.get(strongName);
  }

  private static String resource(String path) {
    try (InputStream input = FixtureServers.class.getResourceAsStream(path)) {
      if (input == null) {
        throw new IOException("Missing test resource " + path);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
