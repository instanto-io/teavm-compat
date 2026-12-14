package com.google.web.bindery.requestfactory.gwt.client;

import com.google.gwt.core.client.GWT;
import com.google.gwt.http.client.Request;
import com.google.gwt.http.client.RequestBuilder;
import com.google.gwt.http.client.RequestCallback;
import com.google.gwt.http.client.RequestException;
import com.google.gwt.http.client.Response;
import com.google.gwt.user.client.Window;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.RequestTransport;
import com.google.web.bindery.requestfactory.shared.ServerFailure;

/** GWT-compatible RequestTransport backed by TeaVM's XHR implementation. */
public class DefaultRequestTransport implements RequestTransport {

  public static final String URL = "gwtRequest";

  private String requestUrl = GWT.getModuleBaseURL() + URL;

  public String getRequestUrl() {
    return requestUrl;
  }

  public void setRequestUrl(String requestUrl) {
    this.requestUrl = requestUrl;
  }

  @Override
  public void send(String payload, TransportReceiver receiver) {
    RequestBuilder builder = createRequestBuilder();
    configureRequestBuilder(builder);
    builder.setRequestData(payload);
    builder.setCallback(createRequestCallback(receiver));
    try {
      builder.send();
    } catch (RequestException e) {
      receiver.onTransportFailure(new ServerFailure(e.getMessage()));
    }
  }

  /** Override to add authentication or other request headers. */
  protected void configureRequestBuilder(RequestBuilder builder) {
    builder.setHeader("Content-Type", RequestFactory.JSON_CONTENT_TYPE_UTF8);
    builder.setHeader("pageurl", Window.Location.getHref());
  }

  protected RequestBuilder createRequestBuilder() {
    return new RequestBuilder(RequestBuilder.POST, getRequestUrl());
  }

  protected RequestCallback createRequestCallback(final TransportReceiver receiver) {
    return new RequestCallback() {
      @Override
      public void onError(Request request, Throwable exception) {
        receiver.onTransportFailure(
            new ServerFailure(
                exception.getMessage() == null ? exception.toString() : exception.getMessage()));
      }

      @Override
      public void onResponseReceived(Request request, Response response) {
        if (response.getStatusCode() == Response.SC_OK) {
          receiver.onTransportSuccess(response.getText());
        } else {
          receiver.onTransportFailure(
              new ServerFailure(
                  "Server Error " + response.getStatusCode() + " " + response.getText()));
        }
      }
    };
  }
}
