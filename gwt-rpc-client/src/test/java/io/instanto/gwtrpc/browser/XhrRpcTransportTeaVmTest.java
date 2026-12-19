package io.instanto.gwtrpc.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import io.instanto.gwtrpc.AsyncRpcTransport;
import io.instanto.gwtrpc.RpcHttpRequest;
import io.instanto.gwtrpc.RpcTransportException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.AsyncEnabled;
import org.teavm.junit.OnlyPlatform;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;
import org.teavm.junit.TestPlatform;

/**
 * Compiles the browser transport with TeaVM from the one JAR, whose JVM transport implements the
 * same {@link AsyncRpcTransport} interface with {@code java.net.http}, and sends a request that
 * cannot connect.
 */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
@AsyncEnabled
@OnlyPlatform(TestPlatform.JAVASCRIPT)
public class XhrRpcTransportTeaVmTest {
  @Test
  public void aNetworkErrorReachesTheCallbackOnceAsATransportError() throws InterruptedException {
    List<Throwable> failures = new ArrayList<>();
    List<String> answers = new ArrayList<>();
    AsyncRpcTransport transport = new XhrRpcTransport(5_000);
    transport.post(
        new RpcHttpRequest("http://127.0.0.1:1/app/echo", "payload", Map.of()),
        new AsyncRpcTransport.Callback() {
          @Override
          public void onSuccess(String responseBody) {
            answers.add(responseBody);
          }

          @Override
          public void onFailure(Throwable failure) {
            failures.add(failure);
          }
        });
    for (int waited = 0; failures.isEmpty() && answers.isEmpty() && waited < 10_000; waited += 20) {
      Thread.sleep(20);
    }
    Thread.sleep(100);
    assertEquals(List.of(), answers);
    assertEquals(1, failures.size());
    assertTrue(failures.get(0) instanceof RpcTransportException);
  }
}
