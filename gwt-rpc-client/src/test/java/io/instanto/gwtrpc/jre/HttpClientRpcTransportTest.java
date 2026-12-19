package io.instanto.gwtrpc.jre;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcHttpRequest;
import io.instanto.gwtrpc.RpcTransportException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpClientRpcTransportTest {
  private static final String ANSWER = "//OK[1,[\"" + "x".repeat(300) + "\"],0,7]";

  private HttpServer server;
  private String base;
  private final Map<String, String> seen =
      Collections.synchronizedMap(new TreeMap<>(String.CASE_INSENSITIVE_ORDER));

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/gzip", exchange -> reply(exchange, 200, true));
    server.createContext("/plain", exchange -> reply(exchange, 200, false));
    server.createContext("/fail", exchange -> reply(exchange, 500, false));
    server.createContext(
        "/brotli",
        exchange -> {
          record(exchange);
          exchange.getResponseHeaders().add("Content-Encoding", "br");
          send(exchange, 200, new byte[] {1, 2, 3});
        });
    server.createContext(
        "/slow",
        exchange -> {
          try {
            Thread.sleep(2_000);
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
          }
          reply(exchange, 200, false);
        });
    server.start();
    base = "http://127.0.0.1:" + server.getAddress().getPort();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  @Test
  void asksForGzipAndDecodesIt() throws Exception {
    assertEquals(ANSWER, new HttpClientRpcTransport().post(request("/gzip", Map.of())));
    assertEquals("gzip", seen.get("Accept-Encoding"));
  }

  @Test
  void readsAnUncompressedAnswer() throws Exception {
    assertEquals(ANSWER, new HttpClientRpcTransport().post(request("/plain", Map.of())));
  }

  @Test
  void sendsTheRequestHeadersAndTheGwtRpcContentType() throws Exception {
    new HttpClientRpcTransport()
        .post(request("/plain", Map.of("X-GWT-Permutation", "ABC", "X-GWT-Module-Base", "/m/")));
    assertEquals("ABC", seen.get("X-GWT-Permutation"));
    assertEquals("/m/", seen.get("X-GWT-Module-Base"));
    assertEquals("text/x-gwt-rpc; charset=UTF-8", seen.get("Content-Type"));
    assertEquals("payload", seen.get("body"));
  }

  @Test
  void leavesTheCallersOwnAcceptEncodingAlone() throws Exception {
    new HttpClientRpcTransport().post(request("/plain", Map.of("Accept-Encoding", "identity")));
    assertEquals("identity", seen.get("Accept-Encoding"));
  }

  @Test
  void aFailureStatusIsATransportError() {
    RpcTransportException failure =
        assertThrows(
            RpcTransportException.class,
            () -> new HttpClientRpcTransport().post(request("/fail", Map.of())));
    assertTrue(failure.getMessage().startsWith("HTTP 500 from " + base), failure.getMessage());
    assertTrue(failure.getMessage().contains(": //OK[1,"), failure.getMessage());
  }

  @Test
  void aCodingItDidNotAskForIsATransportError() {
    RpcTransportException failure =
        assertThrows(
            RpcTransportException.class,
            () -> new HttpClientRpcTransport().post(request("/brotli", Map.of())));
    assertTrue(failure.getMessage().contains("br"), failure.getMessage());
  }

  @Test
  void theAsyncPostDeliversTheAnswerOnce() throws Exception {
    assertEquals(ANSWER, async(new HttpClientRpcTransport(), "/gzip").get(10, TimeUnit.SECONDS));
  }

  @Test
  void aTimeoutReachesTheAsyncCallbackAsATransportError() throws Exception {
    HttpClientRpcTransport transport =
        new HttpClientRpcTransport(HttpClient.newHttpClient(), Duration.ofMillis(200));
    CompletableFuture<String> outcome = async(transport, "/slow");
    Throwable failure =
        assertThrows(Exception.class, () -> outcome.get(10, TimeUnit.SECONDS)).getCause();
    assertInstanceOf(RpcTransportException.class, failure);
  }

  @Test
  void theFetcherDecodesGzipToo() throws Exception {
    CompletableFuture<String> text = new CompletableFuture<>();
    new HttpClientTextFetcher()
        .get(
            base + "/gzip",
            new RpcCallback<>() {
              @Override
              public void onSuccess(String value) {
                text.complete(value);
              }

              @Override
              public void onFailure(Throwable failure) {
                text.completeExceptionally(failure);
              }
            });
    assertEquals(ANSWER, text.get(10, TimeUnit.SECONDS));
    assertEquals("gzip", seen.get("Accept-Encoding"));
  }

  private CompletableFuture<String> async(AsyncRpcTransport transport, String path) {
    CompletableFuture<String> outcome = new CompletableFuture<>();
    transport.post(
        request(path, Map.of()),
        new AsyncRpcTransport.Callback() {
          @Override
          public void onSuccess(String responseBody) {
            if (!outcome.complete(responseBody)) {
              throw new AssertionError("called twice");
            }
          }

          @Override
          public void onFailure(Throwable failure) {
            if (!outcome.completeExceptionally(failure)) {
              throw new AssertionError("called twice");
            }
          }
        });
    return outcome;
  }

  private RpcHttpRequest request(String path, Map<String, String> headers) {
    return new RpcHttpRequest(base + path, "payload", headers);
  }

  private void reply(HttpExchange exchange, int status, boolean gzip) throws IOException {
    record(exchange);
    byte[] body = ANSWER.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
    if (gzip) {
      ByteArrayOutputStream zipped = new ByteArrayOutputStream();
      try (OutputStream out = new GZIPOutputStream(zipped)) {
        out.write(body);
      }
      body = zipped.toByteArray();
      exchange.getResponseHeaders().add("Content-Encoding", "gzip");
    }
    send(exchange, status, body);
  }

  private void record(HttpExchange exchange) throws IOException {
    exchange.getRequestHeaders().forEach((name, values) -> seen.put(name, values.get(0)));
    seen.put("body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
  }

  private static void send(HttpExchange exchange, int status, byte[] body) throws IOException {
    exchange.sendResponseHeaders(status, body.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(body);
    }
  }
}
