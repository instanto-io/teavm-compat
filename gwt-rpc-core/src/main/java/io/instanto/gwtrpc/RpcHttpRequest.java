package io.instanto.gwtrpc;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** One HTTP request produced by the protocol layer. */
public final class RpcHttpRequest {

  private final String url;
  private final String body;
  private final Map<String, String> headers;

  public RpcHttpRequest(String url, String body, Map<String, String> headers) {
    this.url = url;
    this.body = body;
    this.headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
  }

  public String url() {
    return url;
  }

  public String body() {
    return body;
  }

  public Map<String, String> headers() {
    return headers;
  }
}
