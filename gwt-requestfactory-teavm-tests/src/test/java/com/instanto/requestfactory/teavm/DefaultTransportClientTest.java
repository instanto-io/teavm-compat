package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertTrue;

import com.google.gwt.http.client.RequestBuilder;
import com.google.web.bindery.requestfactory.gwt.client.DefaultRequestTransport;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.RequestTransport;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** Verifies the GWT DefaultRequestTransport subclass hooks compile and run. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class DefaultTransportClientTest {

  private static final String BASE =
      "http://localhost:" + RequestFactoryBrowserSuite.PORT + "/app/gwtRequest";

  private static final class HeaderTransport extends DefaultRequestTransport {
    private boolean configured;

    @Override
    protected void configureRequestBuilder(RequestBuilder builder) {
      configured = true;
      builder.setHeader("Content-Type", RequestFactory.JSON_CONTENT_TYPE_UTF8);
    }
  }

  @Test
  public void subclassHooksAreUsed() {
    HeaderTransport transport = new HeaderTransport();
    transport.setRequestUrl(BASE);
    transport.send(
        "{}",
        new RequestTransport.TransportReceiver() {
          @Override
          public void onTransportSuccess(String payload) {}

          @Override
          public void onTransportFailure(ServerFailure failure) {}
        });
    assertTrue(transport.configured);
  }
}
