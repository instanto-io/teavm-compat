package io.instanto.gwtrpc.browser;

import elemental2.core.JsArray;
import elemental2.dom.DomGlobal;
import elemental2.dom.Element;
import elemental2.dom.HTMLScriptElement;
import elemental2.dom.NodeList;
import elemental2.dom.PerformanceEntry;
import io.instanto.gwtrpc.GwtRpcException;
import io.instanto.gwtrpc.RpcCallback;
import io.instanto.gwtrpc.discovery.GwtRpcDeployment;
import io.instanto.gwtrpc.discovery.GwtRpcDeploymentDiscovery;
import java.util.regex.Pattern;
import jsinterop.base.Js;

/**
 * Finds the GWT module base and the active permutation hash from the running page, then delegates
 * to {@link GwtRpcDeploymentDiscovery}.
 *
 * <p>GWT reports the permutation hash through {@code GWT.getPermutationStrongName()}, but that
 * value is compiled into the GWT application. A non-GWT client can recover it from the loaded
 * {@code .cache.js} URL instead. This class looks at resource timing entries first and at script
 * tags second.
 */
public final class BrowserGwtRpcDiscovery {

  private static final Pattern PERMUTATION = Pattern.compile("[0-9A-Fa-f]{32}");

  private BrowserGwtRpcDiscovery() {}

  public static void discover(
      String moduleName, String serviceRelativePath, RpcCallback<GwtRpcDeployment> callback) {
    String moduleBaseUrl;
    String permutationStrongName;
    try {
      moduleBaseUrl = findModuleBaseUrl(moduleName);
      permutationStrongName = findPermutationStrongName(moduleBaseUrl);
    } catch (RuntimeException e) {
      callback.onFailure(e);
      return;
    }
    GwtRpcDeploymentDiscovery.discover(
        moduleBaseUrl, permutationStrongName, serviceRelativePath, new XhrTextFetcher(), callback);
  }

  /** Returns the directory containing {@code <moduleName>.nocache.js}. */
  public static String findModuleBaseUrl(String moduleName) {
    String suffix =
        moduleName == null || moduleName.isEmpty()
            ? ".nocache.js"
            : "/" + moduleName + ".nocache.js";

    NodeList<Element> scripts = DomGlobal.document.getElementsByTagName("script");
    for (int i = 0; i < scripts.getLength(); i++) {
      String src = scriptSource(scripts.getAt(i));
      if (src != null && src.contains(suffix)) {
        int slash = src.lastIndexOf('/');
        if (slash > 0) {
          return src.substring(0, slash + 1);
        }
      }
    }

    JsArray<PerformanceEntry> entries = entries();
    if (moduleName != null && !moduleName.isEmpty()) {
      for (int i = 0; i < entries.getLength(); i++) {
        String name = entries.getAt(i).name;
        if (name != null && name.contains(suffix)) {
          int slash = name.lastIndexOf('/');
          if (slash > 0) {
            return name.substring(0, slash + 1);
          }
        }
      }
    }

    throw new GwtRpcException(
        "Could not find the GWT module base for "
            + moduleName
            + "; configure the endpoint explicitly if the module is loaded from a worker"
            + " or an unusual bootstrap");
  }

  /** Returns the 32-hex permutation hash of the {@code .cache.js} under the module base. */
  public static String findPermutationStrongName(String moduleBaseUrl) {
    String base = moduleBaseUrl.endsWith("/") ? moduleBaseUrl : moduleBaseUrl + "/";

    JsArray<PerformanceEntry> entries = entries();
    for (int i = 0; i < entries.getLength(); i++) {
      String permutation = permutationFrom(base, entries.getAt(i).name);
      if (permutation != null) {
        return permutation;
      }
    }

    NodeList<Element> scripts = DomGlobal.document.getElementsByTagName("script");
    for (int i = 0; i < scripts.getLength(); i++) {
      String permutation = permutationFrom(base, scriptSource(scripts.getAt(i)));
      if (permutation != null) {
        return permutation;
      }
    }

    throw new GwtRpcException(
        "Could not find the loaded GWT permutation under "
            + base
            + "; pass the permutation strong name explicitly");
  }

  private static String permutationFrom(String base, String url) {
    if (url == null || !url.startsWith(base) || !url.endsWith(".cache.js")) {
      return null;
    }
    int tailStart = base.length();
    String fileName = url.substring(tailStart, url.length() - ".cache.js".length());
    int query = fileName.indexOf('?');
    if (query >= 0) {
      fileName = fileName.substring(0, query);
    }
    return PERMUTATION.matcher(fileName).matches() ? fileName : null;
  }

  private static String scriptSource(Element element) {
    HTMLScriptElement script = Js.cast(element);
    return script == null ? null : script.src;
  }

  private static JsArray<PerformanceEntry> entries() {
    if (DomGlobal.document == null
        || DomGlobal.document.defaultView == null
        || DomGlobal.document.defaultView.performance == null) {
      return JsArray.of();
    }
    return DomGlobal.document.defaultView.performance.getEntriesByType("resource");
  }
}
