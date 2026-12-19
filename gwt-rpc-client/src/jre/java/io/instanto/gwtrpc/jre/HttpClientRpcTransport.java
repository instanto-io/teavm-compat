package io.instanto.gwtrpc.jre;

import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.RpcHttpRequest;
import io.instanto.gwtrpc.RpcTransport;
import io.instanto.gwtrpc.RpcTransportException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletionException;

/**
 * Sends GWT-RPC requests with the JDK's {@link HttpClient}: the JVM counterpart of the browser's
 * {@code XhrRpcTransport}.
 *
 * <p>It sends the headers the request carries, including {@code X-GWT-Permutation}, adds the GWT-RPC
 * content type if they have none, and asks for gzip unless they name their own {@code
 * Accept-Encoding}. A non-2xx status, a network failure, a timeout or a body it cannot decode
 * reaches the caller as an {@link RpcTransportException}.
 *
 * <p>{@link #post(RpcHttpRequest, Callback)} does not block: its callback runs on the client's
 * executor. {@link #post(RpcHttpRequest)} blocks the calling thread.
 */
public final class HttpClientRpcTransport implements AsyncRpcTransport, RpcTransport {
  private static final String CONTENT_TYPE = "text/x-gwt-rpc; charset=UTF-8";

  private final HttpClient client;
  private final Duration timeout;

  /** A client that follows redirects, as a browser does, with no timeout. */
  public HttpClientRpcTransport() {
    this(HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build(), null);
  }

  /**
   * @param client the client to send with
   * @param timeout how long to wait for each response, or {@code null} for no limit
   */
  public HttpClientRpcTransport(HttpClient client, Duration timeout) {
    if (client == null) {
      throw new IllegalArgumentException("client must not be null");
    }
    if (timeout != null && (timeout.isNegative() || timeout.isZero())) {
      throw new IllegalArgumentException("timeout must be positive");
    }
    this.client = client;
    this.timeout = timeout;
  }

  @Override
  public void post(RpcHttpRequest request, Callback callback) {
    HttpRequest httpRequest;
    try {
      httpRequest = build(request);
    } catch (RuntimeException invalid) {
      callback.onFailure(failure(request, invalid));
      return;
    }
    client
        .sendAsync(httpRequest, HttpResponse.BodyHandlers.ofByteArray())
        .whenComplete(
            (response, error) -> {
              if (error != null) {
                callback.onFailure(failure(request, error));
                return;
              }
              String body;
              try {
                body = HttpBodies.text(response, "from " + request.url());
              } catch (RuntimeException invalid) {
                callback.onFailure(invalid);
                return;
              }
              callback.onSuccess(body);
            });
  }

  @Override
  public String post(RpcHttpRequest request) throws IOException, InterruptedException {
    HttpResponse<byte[]> response;
    try {
      response = client.send(build(request), HttpResponse.BodyHandlers.ofByteArray());
    } catch (IOException failure) {
      throw new RpcTransportException("Could not call " + request.url(), failure);
    }
    return HttpBodies.text(response, "from " + request.url());
  }

  private HttpRequest build(RpcHttpRequest request) {
    HttpRequest.Builder builder =
        HttpRequest.newBuilder(URI.create(request.url()))
            .POST(HttpRequest.BodyPublishers.ofString(request.body(), StandardCharsets.UTF_8));
    if (timeout != null) {
      builder.timeout(timeout);
    }
    boolean contentType = false;
    boolean acceptEncoding = false;
    for (Map.Entry<String, String> header : request.headers().entrySet()) {
      contentType |= "Content-Type".equalsIgnoreCase(header.getKey());
      acceptEncoding |= "Accept-Encoding".equalsIgnoreCase(header.getKey());
      builder.header(header.getKey(), header.getValue());
    }
    if (!contentType) {
      builder.header("Content-Type", CONTENT_TYPE);
    }
    HttpBodies.acceptGzip(builder, acceptEncoding);
    return builder.build();
  }

  private static Throwable failure(RpcHttpRequest request, Throwable error) {
    Throwable cause = error instanceof CompletionException && error.getCause() != null
        ? error.getCause()
        : error;
    if (cause instanceof RpcTransportException) {
      return cause;
    }
    return new RpcTransportException("Could not call " + request.url(), cause);
  }
}
