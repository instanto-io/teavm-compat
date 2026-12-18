package io.instanto.gwtrpc.servlet;

import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.server.SerializationPolicyProvider;
import jakarta.servlet.ServletContext;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads {@code <strongName>.gwt.rpc} from the web application, where the GWT compiler puts it next
 * to the module, as GWT's {@code RemoteServiceServlet} does.
 *
 * <p>The module base URL in the request must lie inside this servlet's context path; the policy
 * file is read from the same directory relative to the context root. Policies are cached by module
 * base and strong name, including the ones that are missing. A read that fails (the resource exists
 * but could not be read, or the container could not reach where it is kept) is not cached, so the
 * next request tries again.
 */
public final class ServletContextPolicyProvider implements SerializationPolicyProvider {

  private final ServletContext context;
  private final Map<String, SerializationPolicy> cache = new HashMap<>();

  public ServletContextPolicyProvider(ServletContext context) {
    this.context = context;
  }

  @Override
  public SerializationPolicy policy(String moduleBaseUrl, String strongName) {
    if (strongName == null) {
      return null;
    }
    String key = moduleBaseUrl + "\n" + strongName;
    synchronized (cache) {
      if (cache.containsKey(key)) {
        return cache.get(key);
      }
    }
    SerializationPolicy policy;
    try {
      policy = load(moduleBaseUrl, strongName);
    } catch (IOException | RuntimeException e) {
      context.log("ERROR: Could not read the serialization policy for " + strongName, e);
      return null;
    }
    synchronized (cache) {
      cache.put(key, policy);
    }
    return policy;
  }

  private SerializationPolicy load(String moduleBaseUrl, String strongName) throws IOException {
    String modulePath = path(moduleBaseUrl);
    String contextPath = context.getContextPath();
    if (modulePath == null || !modulePath.startsWith(contextPath)) {
      context.log(
          "ERROR: The module path requested, "
              + modulePath
              + ", is not in the same web application as this servlet, "
              + contextPath
              + ". Your module may not be properly configured or your client and server code"
              + " maybe out of date.");
      return null;
    }
    String file = modulePath.substring(contextPath.length()) + strongName + ".gwt.rpc";
    try (InputStream input = context.getResourceAsStream(file)) {
      if (input == null) {
        context.log(
            "ERROR: The serialization policy file '"
                + file
                + "' was not found; did you forget to include it in this deployment?");
        return null;
      }
      try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
        return SerializationPolicyLoader.load(reader);
      }
    }
  }

  /** The path of an absolute URL, without query or fragment; {@code null} if it has none. */
  static String path(String url) {
    if (url == null) {
      return null;
    }
    int scheme = url.indexOf("://");
    if (scheme < 0) {
      return null;
    }
    int start = url.indexOf('/', scheme + 3);
    if (start < 0) {
      return "/";
    }
    int end = url.length();
    int query = url.indexOf('?', start);
    if (query >= 0) {
      end = query;
    }
    int fragment = url.indexOf('#', start);
    if (fragment >= 0 && fragment < end) {
      end = fragment;
    }
    return url.substring(start, end);
  }
}
