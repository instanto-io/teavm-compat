package io.instanto.gwtrpc.browser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class BrowserGwtRpcDiscoveryTest {
  private static final String BASE = "https://host/assets/app/";

  @Test
  void findsModuleBaseWithQueryOrRelativeUrl() {
    assertEquals(
        BASE,
        BrowserGwtRpcDiscovery.moduleBaseFromUrl(
            BASE + "App.nocache.js?v=3", "App", "https://host/"));
    assertEquals(
        BASE,
        BrowserGwtRpcDiscovery.moduleBaseFromUrl(
            "app/App.nocache.js", "App", "https://host/assets/"));
    assertNull(
        BrowserGwtRpcDiscovery.moduleBaseFromUrl(
            BASE + "Other.nocache.js", "App", "https://host/"));
  }

  @Test
  void permutationHandlesQueryFragmentAndRejectsNestedPaths() {
    String permutation = "0123456789ABCDEF0123456789ABCDEF";
    assertEquals(
        permutation,
        BrowserGwtRpcDiscovery.permutationFrom(BASE, BASE + permutation + ".cache.js?x=1", null));
    assertEquals(
        permutation,
        BrowserGwtRpcDiscovery.permutationFrom(BASE, BASE + permutation + ".cache.js#frag", null));
    assertNull(
        BrowserGwtRpcDiscovery.permutationFrom(
            BASE, BASE + "sub/" + permutation + ".cache.js", null));
    assertNull(BrowserGwtRpcDiscovery.permutationFrom(BASE, BASE + "nothex.cache.js", null));
  }
}
