package io.instanto.gwtrpc.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import jakarta.servlet.ServletContext;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ServletContextPolicyProviderTest {
  private static final String POLICY =
      "@FinalFields, false\n"
          + "java.lang.String, true, true, false, false, java.lang.String/2004016611, 2004016611\n";
  private static final String BASE = "https://example.com/app/";

  private final List<String> reads = new ArrayList<>();
  private int failuresLeft;

  @Test
  void loadsAndCachesAPolicyFromTheModuleDirectory() {
    ServletContextPolicyProvider provider = new ServletContextPolicyProvider(context());

    assertNotNull(provider.policy(BASE, "STRONG"));
    assertSame(provider.policy(BASE, "STRONG"), provider.policy(BASE, "STRONG"));
    assertEquals(List.of("/app/STRONG.gwt.rpc"), reads);
  }

  @Test
  void cachesAMissingPolicy() {
    ServletContextPolicyProvider provider = new ServletContextPolicyProvider(context());

    assertNull(provider.policy(BASE, "MISSING"));
    assertNull(provider.policy(BASE, "MISSING"));
    assertEquals(List.of("/app/MISSING.gwt.rpc"), reads);
  }

  /**
   * A container that keeps policies elsewhere (a Worker's static assets) can fail to reach them.
   * That is not "no policy": the next request reads again.
   */
  @Test
  void retriesAPolicyWhoseReadFailed() {
    failuresLeft = 2;
    ServletContextPolicyProvider provider = new ServletContextPolicyProvider(context());

    assertNull(provider.policy(BASE, "STRONG"));
    assertNull(provider.policy(BASE, "STRONG"));
    assertNotNull(provider.policy(BASE, "STRONG"));
    assertNotNull(provider.policy(BASE, "STRONG"));
    assertEquals(3, reads.size());
  }

  @Test
  void refusesAModuleOutsideTheWebApplication() {
    ServletContextPolicyProvider provider = new ServletContextPolicyProvider(context("/shop"));

    assertNull(provider.policy(BASE, "STRONG"));
    assertEquals(List.of(), reads);
  }

  private ServletContext context() {
    return context("");
  }

  private ServletContext context(String contextPath) {
    Map<String, String> files = Map.of("/app/STRONG.gwt.rpc", POLICY);
    return (ServletContext)
        Proxy.newProxyInstance(
            ServletContext.class.getClassLoader(),
            new Class<?>[] {ServletContext.class},
            (proxy, method, args) ->
                switch (method.getName()) {
                  case "getContextPath" -> contextPath;
                  case "log" -> null;
                  case "getResourceAsStream" -> {
                    String path = (String) args[0];
                    reads.add(path);
                    if (failuresLeft > 0) {
                      failuresLeft--;
                      throw new UncheckedIOException(new IOException("binding unavailable"));
                    }
                    String text = files.get(path);
                    yield text == null
                        ? null
                        : new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
                  }
                  default -> throw new UnsupportedOperationException(method.getName());
                });
  }
}
