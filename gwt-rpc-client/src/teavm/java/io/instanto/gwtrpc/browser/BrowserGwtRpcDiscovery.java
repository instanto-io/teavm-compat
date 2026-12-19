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
import java.net.URI;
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
    String scriptBase = moduleBaseFromCurrentScript(moduleName);
    if (scriptBase != null) {
      return scriptBase;
    }

    NodeList<Element> scripts = DomGlobal.document.getElementsByTagName("script");
    for (int i = 0; i < scripts.getLength(); i++) {
      String src = scriptSource(scripts.getAt(i));
      String base = moduleBaseFromUrl(src, moduleName, baseUri());
      if (base != null) {
        return base;
      }
    }

    JsArray<PerformanceEntry> entries = entries();
    for (int i = 0; i < entries.getLength(); i++) {
      String name = entries.getAt(i).name;
      String base = moduleBaseFromUrl(name, moduleName, baseUri());
      if (base != null) {
        return base;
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
    String baseUri = baseUri();

    JsArray<PerformanceEntry> entries = entries();
    for (int i = 0; i < entries.getLength(); i++) {
      String permutation = permutationFrom(base, entries.getAt(i).name, baseUri);
      if (permutation != null) {
        return permutation;
      }
    }

    NodeList<Element> scripts = DomGlobal.document.getElementsByTagName("script");
    for (int i = 0; i < scripts.getLength(); i++) {
      String permutation = permutationFrom(base, scriptSource(scripts.getAt(i)), baseUri);
      if (permutation != null) {
        return permutation;
      }
    }

    throw new GwtRpcException(
        "Could not find the loaded GWT permutation under "
            + base
            + "; pass the permutation strong name explicitly");
  }

  private static String moduleBaseFromCurrentScript(String moduleName) {
    if (DomGlobal.document == null) {
      return null;
    }
    HTMLScriptElement current = DomGlobal.document.currentScript;
    if (current == null) {
      return null;
    }
    return moduleBaseFromUrl(current.src, moduleName, baseUri());
  }

  private static String baseUri() {
    return DomGlobal.document == null ? null : DomGlobal.document.baseURI;
  }

  /** Extracts the module directory from a script URL, ignoring query and fragment parts. */
  static String moduleBaseFromUrl(String url, String moduleName, String baseUri) {
    String resolved = absolutize(url, baseUri);
    if (resolved == null) {
      return null;
    }
    String path = withoutQueryOrFragment(resolved);
    String suffix =
        moduleName == null || moduleName.isEmpty()
            ? ".nocache.js"
            : "/" + moduleName + ".nocache.js";
    if (!path.endsWith(suffix)) {
      return null;
    }
    int slash = path.lastIndexOf('/');
    return slash < 0 ? "./" : path.substring(0, slash + 1);
  }

  static String permutationFrom(String base, String url, String baseUri) {
    String resolved = absolutize(url, baseUri);
    if (resolved == null) {
      return null;
    }
    String path = withoutQueryOrFragment(resolved);
    String normalizedBase = withoutQueryOrFragment(base);
    if (!normalizedBase.endsWith("/")) {
      normalizedBase += "/";
    }
    if (!path.startsWith(normalizedBase) || !path.endsWith(".cache.js")) {
      return null;
    }
    String fileName = path.substring(normalizedBase.length(), path.length() - ".cache.js".length());
    if (fileName.indexOf('/') >= 0) {
      return null;
    }
    return PERMUTATION.matcher(fileName).matches() ? fileName : null;
  }

  /** Resolves a possibly relative URL against the document base URI. */
  static String absolutize(String url, String baseUri) {
    if (url == null || url.isEmpty()) {
      return null;
    }
    if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("//")) {
      if (url.startsWith("//") && baseUri != null) {
        int colon = baseUri.indexOf(':');
        return colon > 0 ? baseUri.substring(0, colon + 1) + url : url;
      }
      return url;
    }
    if (baseUri == null || baseUri.isEmpty()) {
      return url;
    }
    try {
      return URI.create(baseUri).resolve(url).toString();
    } catch (IllegalArgumentException invalid) {
      return url;
    }
  }

  private static String withoutQueryOrFragment(String url) {
    int end = url.length();
    int query = url.indexOf('?');
    if (query >= 0 && query < end) {
      end = query;
    }
    int fragment = url.indexOf('#');
    if (fragment >= 0 && fragment < end) {
      end = fragment;
    }
    return url.substring(0, end);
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
