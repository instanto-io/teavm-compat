package io.instanto.gwtrpc.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLScriptElement;
import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.GwtRpcException;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.RpcHttpRequest;
import io.instanto.gwtrpc.RpcTransportException;
import io.instanto.gwtrpc.discovery.GwtRpcDeployment;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import jsinterop.base.Js;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.AsyncEnabled;
import org.teavm.junit.OnlyPlatform;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;
import org.teavm.junit.TestPlatform;

/**
 * Runs the browser half of the client in the browser, without a server: {@code data:} URLs answer
 * successful requests, a closed port refuses them, and inert script tags stand in for a loaded GWT
 * module.
 */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
@AsyncEnabled
@OnlyPlatform(TestPlatform.JAVASCRIPT)
public class BrowserClientTeaVmTest {
  private static final String UNREACHABLE = "http://127.0.0.1:1/app/";
  private static final String MALFORMED = "http://[::1/app/";
  private static final String PERMUTATION = "0123456789ABCDEF0123456789ABCDEF";

  @Test
  public void theFetcherReadsADataUrl() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrTextFetcher(5_000).get("data:text/plain,policy%20text", outcome);
    outcome.await();
    assertEquals(List.of("policy text"), outcome.answers);
    assertEquals(List.of(), outcome.failures);
  }

  @Test
  public void theFetcherReportsANetworkErrorOnce() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrTextFetcher().get(UNREACHABLE + "policy", outcome);
    outcome.await();
    outcome.assertOneTransportFailure("Network error fetching " + UNREACHABLE + "policy");
  }

  @Test
  public void theFetcherReportsAUrlItCannotOpen() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrTextFetcher(0, true).get(MALFORMED, outcome);
    outcome.await();
    outcome.assertOneTransportFailure("Could not fetch " + MALFORMED);
  }

  @Test
  public void aNegativeTimeoutIsRejected() {
    assertThrows(IllegalArgumentException.class, () -> new XhrTextFetcher(-1));
    assertThrows(IllegalArgumentException.class, () -> new XhrRpcTransport(-1));
  }

  @Test
  public void theTransportReadsTheAnswerWithTheCallersContentType() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrRpcTransport(5_000)
        .post(
            new RpcHttpRequest(
                "data:text/plain,//OK[1,[],0,7]",
                "payload",
                Map.of("Content-Type", "text/x-gwt-rpc; charset=utf-8", "X-GWT-Permutation", "P")),
            outcome.asTransportCallback());
    outcome.await();
    assertEquals(List.of("//OK[1,[],0,7]"), outcome.answers);
  }

  @Test
  public void theTransportAddsTheGwtRpcContentTypeWhenMissing() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrRpcTransport(0, true)
        .post(
            new RpcHttpRequest("data:text/plain,answer", "payload", Map.of()),
            outcome.asTransportCallback());
    outcome.await();
    assertEquals(List.of("answer"), outcome.answers);
  }

  @Test
  public void theTransportReportsAUrlItCannotOpen() throws InterruptedException {
    Outcome<String> outcome = new Outcome<>();
    new XhrRpcTransport()
        .post(new RpcHttpRequest(MALFORMED, "payload", Map.of()), outcome.asTransportCallback());
    outcome.await();
    outcome.assertOneTransportFailure("Could not send GWT-RPC request to " + MALFORMED);
  }

  @Test
  public void theModuleBaseAndPermutationComeFromTheLoadedScripts() {
    HTMLScriptElement loader = inertScript("https://app.example/static/shop/shop.nocache.js?v=3");
    HTMLScriptElement permutation =
        inertScript("https://app.example/static/shop/" + PERMUTATION + ".cache.js");
    try {
      assertEquals(
          "https://app.example/static/shop/", BrowserGwtRpcDiscovery.findModuleBaseUrl("shop"));
      assertEquals(
          PERMUTATION,
          BrowserGwtRpcDiscovery.findPermutationStrongName("https://app.example/static/shop"));
    } finally {
      loader.remove();
      permutation.remove();
    }
  }

  @Test
  public void aModuleThatIsNotLoadedIsReported() {
    GwtRpcException missingModule =
        assertThrows(
            GwtRpcException.class, () -> BrowserGwtRpcDiscovery.findModuleBaseUrl("absent"));
    assertTrue(
        missingModule.getMessage().startsWith("Could not find the GWT module base for absent"));
    GwtRpcException missingPermutation =
        assertThrows(
            GwtRpcException.class,
            () -> BrowserGwtRpcDiscovery.findPermutationStrongName("https://app.example/none/"));
    assertTrue(
        missingPermutation
            .getMessage()
            .startsWith(
                "Could not find the loaded GWT permutation under https://app.example/none/"));
  }

  @Test
  public void discoveryReportsAMissingModuleThroughTheCallback() throws InterruptedException {
    Outcome<GwtRpcDeployment> outcome = new Outcome<>();
    BrowserGwtRpcDiscovery.discover("absent", "service", outcome);
    outcome.await();
    assertEquals(List.of(), outcome.answers);
    assertEquals(1, outcome.failures.size());
    assertTrue(outcome.failures.get(0) instanceof GwtRpcException);
  }

  @Test
  public void relativeAndProtocolRelativeUrlsResolveAgainstTheDocument() {
    assertEquals(
        "https://app.example/shop/shop.nocache.js",
        BrowserGwtRpcDiscovery.absolutize("//app.example/shop/shop.nocache.js", "https://x/"));
    assertEquals(
        "https://x/a/shop/shop.nocache.js",
        BrowserGwtRpcDiscovery.absolutize("shop/shop.nocache.js", "https://x/a/"));
    assertNull(BrowserGwtRpcDiscovery.absolutize("", "https://x/"));
  }

  /** A script tag that the browser neither fetches nor runs, but which still reports its URL. */
  private static HTMLScriptElement inertScript(String src) {
    HTMLScriptElement script = Js.cast(DomGlobal.document.createElement("script"));
    script.type = "text/plain";
    script.src = src;
    DomGlobal.document.body.appendChild(script);
    return script;
  }

  private static final class Outcome<T> implements RpcCallback<T> {
    final List<T> answers = new ArrayList<>();
    final List<Throwable> failures = new ArrayList<>();

    @Override
    public void onSuccess(T value) {
      answers.add(value);
    }

    @Override
    public void onFailure(Throwable failure) {
      failures.add(failure);
    }

    @SuppressWarnings("unchecked")
    AsyncRpcTransport.Callback asTransportCallback() {
      return new AsyncRpcTransport.Callback() {
        @Override
        public void onSuccess(String responseBody) {
          answers.add((T) responseBody);
        }

        @Override
        public void onFailure(Throwable failure) {
          failures.add(failure);
        }
      };
    }

    /** Waits for the first answer, then a little longer, so a second answer would be seen. */
    void await() throws InterruptedException {
      for (int waited = 0;
          answers.isEmpty() && failures.isEmpty() && waited < 10_000;
          waited += 20) {
        Thread.sleep(20);
      }
      Thread.sleep(100);
    }

    void assertOneTransportFailure(String message) {
      assertEquals(List.of(), answers);
      assertEquals(1, failures.size());
      assertTrue(failures.get(0) instanceof RpcTransportException);
      assertEquals(message, failures.get(0).getMessage());
    }
  }
}
