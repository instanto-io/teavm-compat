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
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** How the JVM transport and fetcher report what goes wrong, and how they read awkward answers. */
class HttpClientFailuresTest {
  private static final String MALFORMED = "http://[::1/app/";

  private HttpServer server;
  private String base;

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/empty-failure", exchange -> send(exchange, 503, null, new byte[0]));
    server.createContext(
        "/short-failure",
        exchange ->
            send(exchange, 500, null, "  The call failed  ".getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/broken-gzip",
        exchange -> {
          exchange.getResponseHeaders().add("Content-Encoding", "gzip");
          send(exchange, 200, null, new byte[] {1, 2, 3});
        });
    server.createContext(
        "/broken-gzip-failure",
        exchange -> {
          exchange.getResponseHeaders().add("Content-Encoding", "gzip");
          send(exchange, 500, null, new byte[] {1, 2, 3});
        });
    server.createContext(
        "/latin1",
        exchange ->
            send(
                exchange,
                200,
                "text/plain; format=flowed; charset=\"ISO-8859-1\"",
                "caf\u00e9".getBytes(StandardCharsets.ISO_8859_1)));
    server.createContext(
        "/unknown-charset",
        exchange ->
            send(
                exchange,
                200,
                "text/plain; charset=nope",
                "caf\u00e9".getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/no-charset",
        exchange ->
            send(exchange, 200, "text/plain", "caf\u00e9".getBytes(StandardCharsets.UTF_8)));
    server.createContext(
        "/slow",
        exchange -> {
          try {
            Thread.sleep(2_000);
          } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
          }
          send(exchange, 200, null, new byte[0]);
        });
    server.start();
    base = "http://127.0.0.1:" + server.getAddress().getPort();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  @Test
  void theConstructorsRejectAMissingClientAndANonPositiveTimeout() {
    HttpClient client = HttpClient.newHttpClient();
    assertThrows(IllegalArgumentException.class, () -> new HttpClientRpcTransport(null, null));
    assertThrows(
        IllegalArgumentException.class, () -> new HttpClientRpcTransport(client, Duration.ZERO));
    assertThrows(
        IllegalArgumentException.class,
        () -> new HttpClientRpcTransport(client, Duration.ofSeconds(-1)));
    assertThrows(IllegalArgumentException.class, () -> new HttpClientTextFetcher(null, null));
    assertThrows(
        IllegalArgumentException.class, () -> new HttpClientTextFetcher(client, Duration.ZERO));
    assertThrows(
        IllegalArgumentException.class,
        () -> new HttpClientTextFetcher(client, Duration.ofSeconds(-1)));
  }

  @Test
  void aFailureWithAnEmptyBodyNamesOnlyTheStatus() {
    RpcTransportException failure =
        assertThrows(RpcTransportException.class, () -> post("/empty-failure"));
    assertEquals("HTTP 503 from " + base + "/empty-failure", failure.getMessage());
  }

  @Test
  void aShortFailureBodyIsQuotedWhole() {
    RpcTransportException failure =
        assertThrows(RpcTransportException.class, () -> post("/short-failure"));
    assertEquals("HTTP 500 from " + base + "/short-failure: The call failed", failure.getMessage());
  }

  @Test
  void aFailureBodyThatCannotBeDecodedIsLeftOut() {
    RpcTransportException failure =
        assertThrows(RpcTransportException.class, () -> post("/broken-gzip-failure"));
    assertEquals("HTTP 500 from " + base + "/broken-gzip-failure", failure.getMessage());
  }

  @Test
  void aBrokenGzipAnswerIsATransportError() {
    RpcTransportException failure =
        assertThrows(RpcTransportException.class, () -> post("/broken-gzip"));
    assertEquals(
        "Could not decode the gzip body from " + base + "/broken-gzip", failure.getMessage());
    assertInstanceOf(IOException.class, failure.getCause());
  }

  @Test
  void theCharsetComesFromTheContentTypeAndFallsBackToUtf8() throws Exception {
    assertEquals("caf\u00e9", post("/latin1"));
    assertEquals("caf\u00e9", post("/unknown-charset"));
    assertEquals("caf\u00e9", post("/no-charset"));
  }

  @Test
  void aRefusedConnectionIsATransportError() throws Exception {
    String closed = "http://127.0.0.1:1/app/";
    RpcTransportException blocking =
        assertThrows(
            RpcTransportException.class,
            () -> transport().post(new RpcHttpRequest(closed, "p", Map.of())));
    assertEquals("Could not call " + closed, blocking.getMessage());
    assertInstanceOf(IOException.class, blocking.getCause());

    Throwable async = asyncFailure(transport(), closed);
    assertEquals("Could not call " + closed, async.getMessage());
    assertInstanceOf(IOException.class, async.getCause());

    Throwable fetch = fetchFailure(fetcher(), closed);
    assertEquals("Could not fetch " + closed, fetch.getMessage());
    assertInstanceOf(IOException.class, fetch.getCause());
  }

  @Test
  void aUrlThatCannotBeParsedReachesTheCallback() throws Exception {
    Throwable async = asyncFailure(transport(), MALFORMED);
    assertEquals("Could not call " + MALFORMED, async.getMessage());
    assertInstanceOf(IllegalArgumentException.class, async.getCause());

    Throwable fetch = fetchFailure(fetcher(), MALFORMED);
    assertEquals("Could not fetch " + MALFORMED, fetch.getMessage());
    assertInstanceOf(IllegalArgumentException.class, fetch.getCause());
  }

  @Test
  void theFetcherTimesOut() throws Exception {
    HttpClientTextFetcher fetcher =
        new HttpClientTextFetcher(HttpClient.newHttpClient(), Duration.ofMillis(200));
    Throwable failure = fetchFailure(fetcher, base + "/slow");
    assertEquals("Could not fetch " + base + "/slow", failure.getMessage());
    assertInstanceOf(HttpTimeoutException.class, failure.getCause());
  }

  @Test
  void theFetcherReportsAFailureStatus() throws Exception {
    Throwable failure = fetchFailure(fetcher(), base + "/short-failure");
    assertInstanceOf(RpcTransportException.class, failure);
    assertEquals(
        "HTTP 500 fetching " + base + "/short-failure: The call failed", failure.getMessage());
  }

  @Test
  void theAsyncPostPassesOnADecodingFailureUnwrapped() throws Exception {
    Throwable failure = asyncFailure(transport(), base + "/broken-gzip");
    assertEquals(
        "Could not decode the gzip body from " + base + "/broken-gzip", failure.getMessage());
  }

  private String post(String path) throws IOException, InterruptedException {
    return transport()
        .post(new RpcHttpRequest(base + path, "payload", Map.of("Content-Type", "text/plain")));
  }

  private static Throwable asyncFailure(AsyncRpcTransport transport, String url) throws Exception {
    CompletableFuture<String> outcome = new CompletableFuture<>();
    transport.post(
        new RpcHttpRequest(url, "payload", Map.of()),
        new AsyncRpcTransport.Callback() {
          @Override
          public void onSuccess(String responseBody) {
            outcome.complete(responseBody);
          }

          @Override
          public void onFailure(Throwable failure) {
            outcome.completeExceptionally(failure);
          }
        });
    return failureOf(outcome);
  }

  private static Throwable fetchFailure(HttpClientTextFetcher fetcher, String url)
      throws Exception {
    CompletableFuture<String> outcome = new CompletableFuture<>();
    fetcher.get(
        url,
        new RpcCallback<>() {
          @Override
          public void onSuccess(String value) {
            outcome.complete(value);
          }

          @Override
          public void onFailure(Throwable failure) {
            outcome.completeExceptionally(failure);
          }
        });
    return failureOf(outcome);
  }

  private static Throwable failureOf(CompletableFuture<String> outcome) throws Exception {
    ExecutionException failed =
        assertThrows(ExecutionException.class, () -> outcome.get(10, TimeUnit.SECONDS));
    assertTrue(failed.getCause() instanceof RpcTransportException, failed.getCause().toString());
    return failed.getCause();
  }

  /** Clients with a timeout, so a request nothing answers fails the test instead of hanging it. */
  private static HttpClientRpcTransport transport() {
    return new HttpClientRpcTransport(HttpClient.newHttpClient(), Duration.ofSeconds(5));
  }

  private static HttpClientTextFetcher fetcher() {
    return new HttpClientTextFetcher(HttpClient.newHttpClient(), Duration.ofSeconds(5));
  }

  private static void send(HttpExchange exchange, int status, String contentType, byte[] body)
      throws IOException {
    if (contentType != null) {
      exchange.getResponseHeaders().add("Content-Type", contentType);
    }
    exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(body);
    }
  }
}
