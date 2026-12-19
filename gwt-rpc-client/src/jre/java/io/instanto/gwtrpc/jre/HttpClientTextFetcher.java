package io.instanto.gwtrpc.jre;

import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcTransportException;
import io.instanto.gwtrpc.discovery.GwtRpcDeploymentDiscovery;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletionException;

/**
 * Fetches the GWT module's {@code .cache.js} and {@code .gwt.rpc} files for {@link
 * GwtRpcDeploymentDiscovery} with the JDK's {@link HttpClient}: the JVM counterpart of the
 * browser's {@code XhrTextFetcher}. It asks for gzip and decodes it. The callback runs on the
 * client's executor, exactly once.
 */
public final class HttpClientTextFetcher implements GwtRpcDeploymentDiscovery.TextFetcher {
  private final HttpClient client;
  private final Duration timeout;

  /** A client that follows redirects, as a browser does, with no timeout. */
  public HttpClientTextFetcher() {
    this(HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build(), null);
  }

  /**
   * @param client the client to fetch with
   * @param timeout how long to wait for each response, or {@code null} for no limit
   */
  public HttpClientTextFetcher(HttpClient client, Duration timeout) {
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
  public void get(String url, RpcCallback<String> callback) {
    HttpRequest request;
    try {
      HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url)).GET();
      if (timeout != null) {
        builder.timeout(timeout);
      }
      HttpBodies.acceptGzip(builder, false);
      request = builder.build();
    } catch (RuntimeException invalid) {
      callback.onFailure(new RpcTransportException("Could not fetch " + url, invalid));
      return;
    }
    client
        .sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
        .whenComplete(
            (response, error) -> {
              if (error != null) {
                Throwable cause =
                    error instanceof CompletionException && error.getCause() != null
                        ? error.getCause()
                        : error;
                callback.onFailure(new RpcTransportException("Could not fetch " + url, cause));
                return;
              }
              String text;
              try {
                text = HttpBodies.text(response, "fetching " + url);
              } catch (RuntimeException invalid) {
                callback.onFailure(invalid);
                return;
              }
              callback.onSuccess(text);
            });
  }
}
