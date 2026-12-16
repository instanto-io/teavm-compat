package io.instanto.gwtrpc.server;

import io.instanto.gwtrpc.policy.SerializationPolicy;

/**
 * Finds the serialization policy a request names. A GWT deployment has one {@code
 * <strongName>.gwt.rpc} file per service per compile; a servlet loads it from the module base, a
 * Worker from its assets.
 */
public interface SerializationPolicyProvider {

  /**
   * @param moduleBaseUrl the module base URL from the request
   * @param strongName the policy strong name from the request
   * @return the policy, or {@code null} if this deployment does not have it
   */
  SerializationPolicy policy(String moduleBaseUrl, String strongName);
}
