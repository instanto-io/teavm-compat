package io.instanto.gwtrpc.fixture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.GwtRpcAsyncClient;
import io.instanto.gwtrpc.GwtRpcEndpoint;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcRemoteException;
import io.instanto.gwtrpc.RpcTransport;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Uses the generated typed stub against a real GWT-RPC servlet. The stub is the same artifact a
 * TeaVM/Verrai application will consume.
 */
class GwtRpcIntegrationTest {

  private static final String STRONG_NAME = "FIXTUREPOLICY0000000000000000000";
  private static final String PERMUTATION = "FIXTUREPERMUTATION000000000000000";

  private static Server server;
  private static EchoService_GwtRpcStub stub;
  private static EchoService_AsyncAdapter asyncAdapter;

  @BeforeAll
  static void startServer() throws Exception {
    com.google.gwt.user.server.rpc.SerializationPolicy serverPolicy =
        TestPolicies.fixtureServerPolicy();

    server = new Server(0);
    ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    context.setContextPath("/");
    context.addServlet(new ServletHolder(new EchoServiceImpl(serverPolicy)), "/app/echo");
    server.setHandler(context);
    server.start();

    int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    String base = "http://127.0.0.1:" + port + "/app/";

    SerializationPolicy policy = SerializationPolicyLoader.parse(TestPolicies.fixturePolicyText());
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    GwtRpcEndpoint endpoint = new GwtRpcEndpoint(base, STRONG_NAME, PERMUTATION, policy, registry);
    GwtRpcAsyncClient client =
        new GwtRpcAsyncClient(endpoint, AsyncRpcTransport.from(httpTransport()));
    stub = new EchoService_GwtRpcStub(client);
    asyncAdapter = new EchoService_AsyncAdapter(client);
  }

  @AfterAll
  static void stopServer() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @Test
  void invokesStringMethodWithStringArgument() {
    Outcome<String> outcome = await(callback -> stub.hello("Ada", callback));
    assertNull(outcome.failure);
    assertEquals("hello Ada", outcome.value);
  }

  @Test
  void readsStringArrayReturn() {
    Outcome<String[]> outcome = await(stub::names);
    assertNull(outcome.failure);
    assertArrayEquals(new String[] {"alpha", "beta", "gamma"}, outcome.value);
  }

  @Test
  void invokesPrimitiveMethod() {
    Outcome<Integer> outcome = await(callback -> stub.add(20, 22, callback));
    assertNull(outcome.failure);
    assertEquals(42, outcome.value);
  }

  @Test
  void roundTripsDtoWithEnumDateAndArrays() {
    EchoResult value = new EchoResult();
    EchoResult child = new EchoResult();
    child.count = 99;
    child.message = "child";
    value.children = new EchoResult[] {child};
    value.count = 7;
    value.created = new java.util.Date(1_700_000_000_000L);
    value.kind = EchoKind.BETA;
    value.kinds = new EchoKind[] {EchoKind.ALPHA, EchoKind.GAMMA};
    value.message = "round trip";
    value.notes = new ArrayList<>(Arrays.asList("one", "two"));
    value.numbers = new Integer[] {1, 2, null};
    value.tags = new String[] {"x", "y"};

    Outcome<EchoResult> outcome = await(callback -> stub.echo(value, callback));
    assertNull(outcome.failure);
    EchoResult echoed = outcome.value;

    assertEquals(8, echoed.count);
    assertEquals(value.created, echoed.created);
    assertEquals(EchoKind.BETA, echoed.kind);
    assertEquals("round trip", echoed.message);
    assertEquals(Arrays.asList("one", "two"), echoed.notes);
    assertArrayEquals(new String[] {"x", "y"}, echoed.tags);
    assertEquals(1, echoed.children.length);
    assertEquals(99, echoed.children[0].count);
    assertEquals("child", echoed.children[0].message);
    assertArrayEquals(new EchoKind[] {EchoKind.ALPHA, EchoKind.GAMMA}, echoed.kinds);
    assertArrayEquals(new Integer[] {1, 2, null}, echoed.numbers);
  }

  @Test
  void preservesObjectCycles() {
    EchoResult value = new EchoResult();
    EchoResult child = new EchoResult();
    value.count = 1;
    child.count = 2;
    value.children = new EchoResult[] {child};
    child.children = new EchoResult[] {value};

    Outcome<EchoResult> outcome = await(callback -> stub.echo(value, callback));
    assertNull(outcome.failure);
    EchoResult echoed = outcome.value;
    EchoResult decodedChild = echoed.children[0];
    EchoResult decodedValue = decodedChild.children[0];
    assertEquals(2, decodedChild.count);
    assertSame(decodedChild, decodedValue.children[0]);
  }

  @Test
  void keepsGwtAsyncCallbackCallSites() {
    String[] value = new String[1];
    Throwable[] failure = new Throwable[1];
    asyncAdapter.hello(
        "Grace",
        new com.google.gwt.user.client.rpc.AsyncCallback<>() {
          @Override
          public void onSuccess(String result) {
            value[0] = result;
          }

          @Override
          public void onFailure(Throwable caught) {
            failure[0] = caught;
          }
        });
    assertNull(failure[0]);
    assertEquals("hello Grace", value[0]);
  }

  @Test
  void roundTripsGenericDto() {
    Box<String> box = new Box<>();
    box.label = "generic";
    box.value = "payload";
    box.values = new ArrayList<>(Arrays.asList("one", "two"));

    Outcome<Box<String>> outcome = await(callback -> stub.box(box, callback));
    assertNull(outcome.failure);
    assertEquals("generic", outcome.value.label);
    assertEquals("payload", outcome.value.value);
    assertEquals(Arrays.asList("one", "two"), outcome.value.values);
  }

  @Test
  void roundTripsList() {
    Outcome<List<String>> outcome =
        await(callback -> stub.reverse(new ArrayList<>(Arrays.asList("a", "b", "c")), callback));
    assertNull(outcome.failure);
    assertEquals(Arrays.asList("c", "b", "a"), outcome.value);
  }

  @Test
  void roundTripsMap() {
    Outcome<Map<String, Integer>> outcome =
        await(callback -> stub.counts(new ArrayList<>(Arrays.asList("a", "b", "a")), callback));
    assertNull(outcome.failure);
    assertEquals(2, outcome.value.get("a"));
    assertEquals(1, outcome.value.get("b"));
  }

  @Test
  void roundTripsEnum() {
    Outcome<EchoKind> outcome = await(callback -> stub.next(EchoKind.ALPHA, callback));
    assertNull(outcome.failure);
    assertEquals(EchoKind.BETA, outcome.value);
  }

  @Test
  void decodesDeclaredException() {
    Outcome<Void> outcome = await(callback -> stub.fail("nope", callback));
    assertInstanceOf(RpcRemoteException.class, outcome.failure);
    RpcRemoteException failure = (RpcRemoteException) outcome.failure;
    assertInstanceOf(IllegalArgumentException.class, failure.value());
    assertEquals("nope", ((Throwable) failure.value()).getMessage());
  }

  private static <T> Outcome<T> await(Consumer<RpcCallback<T>> call) {
    Outcome<T> outcome = new Outcome<>();
    call.accept(
        new RpcCallback<>() {
          @Override
          public void onSuccess(T value) {
            outcome.value = value;
          }

          @Override
          public void onFailure(Throwable failure) {
            outcome.failure = failure;
          }
        });
    return outcome;
  }

  private static final class Outcome<T> {
    T value;
    Throwable failure;
  }

  private static RpcTransport httpTransport() {
    HttpClient http = HttpClient.newHttpClient();
    return request -> {
      HttpRequest.Builder builder =
          HttpRequest.newBuilder(URI.create(request.url()))
              .POST(HttpRequest.BodyPublishers.ofString(request.body(), StandardCharsets.UTF_8));
      for (Map.Entry<String, String> header : request.headers().entrySet()) {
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
