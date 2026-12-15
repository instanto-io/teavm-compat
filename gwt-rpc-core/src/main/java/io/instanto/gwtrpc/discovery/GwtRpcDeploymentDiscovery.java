package io.instanto.gwtrpc.discovery;

import io.instanto.gwtrpc.GwtRpcException;
import io.instanto.gwtrpc.RpcCallback;

/**
 * Resolves a deployment from the artifacts the GWT compiler already publishes:
 *
 * <ol>
 *   <li>fetch {@code <moduleBase><permutation>.cache.js};
 *   <li>find the service policy strong name next to the {@code @RemoteServiceRelativePath} literal;
 *   <li>fetch {@code <moduleBase><policyStrongName>.gwt.rpc}.
 * </ol>
 *
 * <p>No server endpoint is added. The caller supplies the module base and permutation hash, which a
 * browser can obtain from the loaded module; see {@code gwt-rpc-browser}.
 */
public final class GwtRpcDeploymentDiscovery {

  /** Fetches a text resource. The callback must be invoked exactly once. */
  public interface TextFetcher {
    void get(String url, RpcCallback<String> callback);
  }

  private GwtRpcDeploymentDiscovery() {}

  public static void discover(
      String moduleBaseUrl,
      String permutationStrongName,
      String serviceRelativePath,
      TextFetcher fetcher,
      RpcCallback<GwtRpcDeployment> callback) {
    String base = moduleBaseUrl.endsWith("/") ? moduleBaseUrl : moduleBaseUrl + "/";
    String cacheUrl = base + permutationStrongName + ".cache.js";

    fetcher.get(
        cacheUrl,
        new RpcCallback<>() {
          @Override
          public void onSuccess(String cacheJavaScript) {
            String policyStrongName;
            try {
              policyStrongName =
                  StrongNameDiscovery.fromCompiledModule(cacheJavaScript, serviceRelativePath);
            } catch (RuntimeException e) {
              callback.onFailure(e);
              return;
            }

            String policyUrl = base + policyStrongName + ".gwt.rpc";
            fetcher.get(
                policyUrl,
                new RpcCallback<>() {
                  @Override
                  public void onSuccess(String policyText) {
                    callback.onSuccess(
                        new GwtRpcDeployment(
                            base, permutationStrongName, policyStrongName, policyText));
                  }

                  @Override
                  public void onFailure(Throwable failure) {
                    callback.onFailure(
                        new GwtRpcException("Could not load GWT-RPC policy " + policyUrl, failure));
                  }
                });
          }

          @Override
          public void onFailure(Throwable failure) {
            callback.onFailure(
                new GwtRpcException("Could not load compiled GWT module " + cacheUrl, failure));
          }
        });
  }
}
