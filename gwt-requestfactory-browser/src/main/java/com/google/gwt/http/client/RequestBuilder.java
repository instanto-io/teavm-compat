package com.google.gwt.http.client;

import java.util.LinkedHashMap;
import java.util.Map;

/** TeaVM-compatible subset of GWT's XMLHttpRequest-backed RequestBuilder. */
public class RequestBuilder {

  public static final String GET = "GET";
  public static final String POST = "POST";
  public static final String PUT = "PUT";
  public static final String DELETE = "DELETE";
  public static final String HEAD = "HEAD";

  private final String httpMethod;
  private final String url;
  private final Map<String, String> headers = new LinkedHashMap<>();
  private String requestData;
  private RequestCallback callback;
  private int timeoutMillis;

  public RequestBuilder(String httpMethod, String url) {
    this.httpMethod = httpMethod;
    this.url = url;
  }

  public String getUrl() {
    return url;
  }

  public void setHeader(String header, String value) {
    headers.put(header, value);
  }

  public void setRequestData(String data) {
    this.requestData = data;
  }

  public void setCallback(RequestCallback callback) {
    this.callback = callback;
  }

  public void setTimeoutMillis(int timeoutMillis) {
    this.timeoutMillis = timeoutMillis;
  }

  public Request send() throws RequestException {
    if (callback == null) {
      throw new RequestException("No RequestCallback set");
    }
    elemental2.dom.XMLHttpRequest xhr = new elemental2.dom.XMLHttpRequest();
    Request request = new Request(xhr);
    try {
      xhr.open(httpMethod, url, true);
      if (timeoutMillis > 0) {
        xhr.timeout = timeoutMillis;
      }
      for (Map.Entry<String, String> header : headers.entrySet()) {
        xhr.setRequestHeader(header.getKey(), header.getValue());
      }
      xhr.onload =
          event -> {
            callback.onResponseReceived(request, new Response(xhr));
          };
      xhr.onerror =
          event -> {
            callback.onError(request, new RuntimeException("Network error calling " + url));
            return null;
          };
      xhr.ontimeout =
          event -> {
            callback.onError(request, new RuntimeException("Request timed out: " + url));
          };
      xhr.send(requestData == null ? "" : requestData);
      return request;
    } catch (RuntimeException e) {
      throw new RequestException("Could not send request to " + url, e);
    }
  }
}
