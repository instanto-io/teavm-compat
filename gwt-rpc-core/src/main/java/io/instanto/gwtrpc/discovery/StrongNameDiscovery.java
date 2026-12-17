package io.instanto.gwtrpc.discovery;

import io.instanto.gwtrpc.GwtRpcException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts a deployed serialization-policy strong name from compiled GWT JavaScript.
 *
 * <p>The GWT compiler emits one policy file per RPC service proxy. A minified proxy constructor
 * looks like:
 *
 * <pre>
 * Cw.call(this, xe(), 'Replays', '196878C08D549E7E3070984AB75A9DFE', _C)
 * </pre>
 *
 * <p>The relative path is the value of {@code @RemoteServiceRelativePath} on the service interface,
 * which is available to generated callers at build time. Looking for that literal first keeps
 * discovery robust when a module contains several RPC services.
 */
public final class StrongNameDiscovery {

  private static final Pattern STRONG_NAME =
      Pattern.compile("(?<![0-9A-Fa-f])[0-9A-Fa-f]{32}(?![0-9A-Fa-f])");

  private static final Pattern QUOTED_STRONG_NAME = Pattern.compile("['\"]([0-9A-Fa-f]{32})['\"]");

  private static final int SEARCH_WINDOW = 512;

  private StrongNameDiscovery() {}

  /**
   * Finds the strong name associated with a service relative path.
   *
   * @param compiledModuleJs the contents of a {@code .cache.js} permutation
   * @param serviceRelativePath the literal from {@code @RemoteServiceRelativePath}
   * @return the 32-hex strong name
   */
  public static String fromCompiledModule(String compiledModuleJs, String serviceRelativePath) {
    if (compiledModuleJs == null || compiledModuleJs.isEmpty()) {
      throw new GwtRpcException("Compiled GWT module is empty");
    }
    if (serviceRelativePath != null && !serviceRelativePath.isEmpty()) {
      // Prefer the GWT proxy constructor shape: the service path literal is immediately followed
      // by the strong-name literal (Cw.call(this, xe(), 'Replays', 'HASH', _C)). This is immune to
      // other hashes or literals appearing nearby in the same permutation.
      String adjacent = adjacentStrongName(compiledModuleJs, serviceRelativePath);
      if (adjacent != null) {
        return adjacent;
      }

      String nearest = null;
      int nearestDistance = Integer.MAX_VALUE;
      boolean tie = false;
      for (int occurrence : literalOccurrences(compiledModuleJs, serviceRelativePath)) {
        int from = Math.max(0, occurrence - SEARCH_WINDOW);
        int to = Math.min(compiledModuleJs.length(), occurrence + SEARCH_WINDOW);
        Matcher matcher = QUOTED_STRONG_NAME.matcher(compiledModuleJs.substring(from, to));
        while (matcher.find()) {
          int absolute = from + matcher.start(1);
          int distance = Math.abs(absolute - occurrence);
          String candidate = matcher.group(1).toUpperCase();
          if (distance < nearestDistance) {
            nearestDistance = distance;
            nearest = candidate;
            tie = false;
          } else if (distance == nearestDistance && !candidate.equals(nearest)) {
            tie = true;
          }
        }
      }
      if (nearest != null && !tie) {
        return nearest;
      }
      if (nearest != null) {
        throw new GwtRpcException(
            "Several strong names are equally close to service path '" + serviceRelativePath + "'");
      }
    }

    List<String> all = candidates(compiledModuleJs);
    if (all.size() == 1) {
      return all.get(0);
    }
    throw new GwtRpcException(
        "Could not identify a single GWT-RPC strong name"
            + (serviceRelativePath == null ? "" : " for service path '" + serviceRelativePath + "'")
            + "; candidates: "
            + all);
  }

  private static String adjacentStrongName(String source, String serviceRelativePath) {
    String quoted = Pattern.quote(serviceRelativePath);
    Pattern adjacent =
        Pattern.compile(
            "(?:'" + quoted + "'|\"" + quoted + "\")\\s*,\\s*['\"]([0-9A-Fa-f]{32})['\"]");
    Matcher matcher = adjacent.matcher(source);
    String found = null;
    while (matcher.find()) {
      String candidate = matcher.group(1).toUpperCase();
      if (found == null) {
        found = candidate;
      } else if (!found.equals(candidate)) {
        throw new GwtRpcException(
            "Several strong names follow service path '"
                + serviceRelativePath
                + "': "
                + found
                + ", "
                + candidate);
      }
    }
    return found;
  }

  /** Returns every distinct 32-hex candidate in source order. */
  public static List<String> candidates(String compiledModuleJs) {
    Set<String> found = new LinkedHashSet<>();
    Matcher matcher = STRONG_NAME.matcher(compiledModuleJs);
    while (matcher.find()) {
      found.add(matcher.group().toUpperCase());
    }
    return new ArrayList<>(found);
  }

  private static List<Integer> literalOccurrences(String source, String value) {
    List<Integer> occurrences = new ArrayList<>();
    int from = 0;
    while (true) {
      int index = source.indexOf(value, from);
      if (index < 0) {
        return occurrences;
      }
      occurrences.add(index);
      from = index + value.length();
    }
  }
}
