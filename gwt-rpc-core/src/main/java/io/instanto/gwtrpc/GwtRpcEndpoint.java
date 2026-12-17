package io.instanto.gwtrpc;

import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.ResponsePayload;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/** Configuration and payload handling shared by synchronous and asynchronous GWT-RPC clients. */
public final class GwtRpcEndpoint {

  public static final String CONTENT_TYPE = "text/x-gwt-rpc; charset=UTF-8";
  public static final String PERMUTATION_HEADER = "X-GWT-Permutation";
  public static final String MODULE_BASE_HEADER = "X-GWT-Module-Base";

  private final String moduleBaseUrl;
  private final String strongName;
  private final String permutationStrongName;
  private final SerializationPolicy policy;
  private final SerializationRegistry registry;

  /**
   * Placeholder sent when a pure TeaVM client has no GWT permutation. The stock GWT 2.11+ servlet
   * only checks that the header is present. A server with a stricter filter must be given the real
   * GWT permutation hash.
   */
  public static final String TEAVM_PERMUTATION = "teavm";

  public GwtRpcEndpoint(
      String moduleBaseUrl,
      String strongName,
      String permutationStrongName,
      SerializationPolicy policy,
      SerializationRegistry registry) {
    this.moduleBaseUrl = normalizeBase(moduleBaseUrl);
    this.strongName = strongName;
    this.permutationStrongName =
        permutationStrongName == null ? TEAVM_PERMUTATION : permutationStrongName;
    this.policy = policy;
    this.registry = registry;
  }

  public String moduleBaseUrl() {
    return moduleBaseUrl;
  }

  public String strongName() {
    return strongName;
  }

  public String permutationStrongName() {
    return permutationStrongName;
  }

  public SerializationPolicy policy() {
    return policy;
  }

  public SerializationRegistry registry() {
    return registry;
  }

  public SerializationStreamWriter newRequest() {
    SerializationStreamWriter writer = new SerializationStreamWriter(policy, registry);
    writer.prepareToWrite(moduleBaseUrl, strongName);
    return writer;
  }

  public String serviceUrl(String relativePath) {
    if (relativePath == null) {
      throw new IllegalArgumentException("relativePath is required");
    }
    if (relativePath.startsWith("http://") || relativePath.startsWith("https://")) {
      return relativePath;
    }
    // Resolve like a browser: a relative path joins the module base, a leading slash is
    // origin-relative, and "." / ".." segments are normalised.
    try {
      return URI.create(moduleBaseUrl).resolve(relativePath).toString();
    } catch (IllegalArgumentException invalid) {
      throw new IllegalArgumentException(
          "Invalid GWT-RPC service path '" + relativePath + "'", invalid);
    }
  }

  public RpcHttpRequest httpRequest(String relativePath, SerializationStreamWriter request) {
    Map<String, String> headers = new LinkedHashMap<>();
    headers.put("Content-Type", CONTENT_TYPE);
    headers.put(MODULE_BASE_HEADER, moduleBaseUrl);
    if (permutationStrongName != null) {
      headers.put(PERMUTATION_HEADER, permutationStrongName);
    }
    return new RpcHttpRequest(serviceUrl(relativePath), request.finish(), headers);
  }

  /**
   * Parses a response and returns a reader positioned at the return value.
   *
   * @throws RpcRemoteException for a {@code //EX} response
   */
  public SerializationStreamReader decode(String responseBody) {
    ResponsePayload payload = ResponsePayload.parse(responseBody);
    SerializationStreamReader reader = new SerializationStreamReader(payload, registry);
    if (!payload.success()) {
      Object value = null;
      if (reader.hasValue()) {
        try {
          value = reader.readObject();
        } catch (SerializationException ignored) {
          // The app may not have registered a serializer for the declared
          // exception. Keep the raw response available in that case.
        }
      }
      throw new RpcRemoteException(payload.raw(), value);
    }
    return reader;
  }

  private static String normalizeBase(String base) {
    if (base == null || base.isEmpty()) {
      throw new IllegalArgumentException("moduleBaseUrl is required");
    }
    return base.endsWith("/") ? base : base + "/";
  }
}
