package io.instanto.gwtrpc.discovery;

import io.instanto.gwtrpc.GwtRpcEndpoint;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;

/**
 * The three deployment values a GWT-RPC client needs, plus the policy text.
 *
 * <p>A deployment is identified by the module base URL, the permutation strong name (the {@code
 * .cache.js} hash, sent in {@code X-GWT-Permutation}) and the policy strong name (the {@code
 * .gwt.rpc} file name, sent in the request body).
 */
public final class GwtRpcDeployment {

  private final String moduleBaseUrl;
  private final String permutationStrongName;
  private final String policyStrongName;
  private final String policyText;
  private transient SerializationPolicy parsedPolicy;

  public GwtRpcDeployment(
      String moduleBaseUrl,
      String permutationStrongName,
      String policyStrongName,
      String policyText) {
    if (moduleBaseUrl == null || moduleBaseUrl.isEmpty()) {
      throw new IllegalArgumentException("moduleBaseUrl is required");
    }
    this.moduleBaseUrl = moduleBaseUrl.endsWith("/") ? moduleBaseUrl : moduleBaseUrl + "/";
    this.permutationStrongName = permutationStrongName;
    this.policyStrongName = policyStrongName;
    this.policyText = policyText;
  }

  public String moduleBaseUrl() {
    return moduleBaseUrl;
  }

  public String permutationStrongName() {
    return permutationStrongName;
  }

  public String policyStrongName() {
    return policyStrongName;
  }

  public String policyText() {
    return policyText;
  }

  public synchronized SerializationPolicy policy() {
    if (parsedPolicy == null) {
      parsedPolicy = SerializationPolicyLoader.parse(policyText);
    }
    return parsedPolicy;
  }

  public GwtRpcEndpoint endpoint(SerializationRegistry registry) {
    return new GwtRpcEndpoint(
        moduleBaseUrl, policyStrongName, permutationStrongName, policy(), registry);
  }

  public GwtRpcEndpoint endpoint() {
    SerializationPolicy policy = policy();
    return endpoint(SerializationRegistry.standard(policy));
  }
}
