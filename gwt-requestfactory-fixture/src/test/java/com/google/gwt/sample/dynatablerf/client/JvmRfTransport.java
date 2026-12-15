package com.google.gwt.sample.dynatablerf.client;

import io.instanto.requestfactory.client.RfTransport;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/** Blocking JVM transport for the fixture test. */
public final class JvmRfTransport implements RfTransport {

  private final String url;
  private final HttpClient http = HttpClient.newHttpClient();

  public JvmRfTransport(String url) {
    this.url = url;
  }

  @Override
  public void send(String ignored, String payload, Callback callback) {
    try {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create(url))
              .header("Content-Type", "application/json; charset=utf-8")
              .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
              .build();
      HttpResponse<String> response =
          http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() != 200) {
        callback.onFailure(
            new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body()));
      } else {
        callback.onSuccess(response.body());
      }
    } catch (Exception e) {
      callback.onFailure(e);
    }
  }
}
