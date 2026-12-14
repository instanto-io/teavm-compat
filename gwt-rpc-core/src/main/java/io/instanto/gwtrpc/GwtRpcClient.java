package io.instanto.gwtrpc;

import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/**
 * Synchronous GWT-RPC client. Useful on a JVM or in a worker; a browser application should use
 * {@link GwtRpcAsyncClient} instead.
 */
public final class GwtRpcClient {

  private final GwtRpcEndpoint endpoint;
  private final RpcTransport transport;

  public GwtRpcClient(
      String moduleBaseUrl,
      String strongName,
      SerializationPolicy policy,
      SerializationRegistry registry,
      RpcTransport transport) {
    this(moduleBaseUrl, strongName, strongName, policy, registry, transport);
  }

  public GwtRpcClient(
      String moduleBaseUrl,
      String strongName,
      String permutationStrongName,
      SerializationPolicy policy,
      SerializationRegistry registry,
      RpcTransport transport) {
    this(
        new GwtRpcEndpoint(moduleBaseUrl, strongName, permutationStrongName, policy, registry),
        transport);
  }

  public GwtRpcClient(GwtRpcEndpoint endpoint, RpcTransport transport) {
    this.endpoint = endpoint;
    this.transport = transport;
  }

  public GwtRpcEndpoint endpoint() {
    return endpoint;
  }

  public SerializationStreamWriter newRequest() {
    return endpoint.newRequest();
  }

  public String serviceUrl(String relativePath) {
    return endpoint.serviceUrl(relativePath);
  }

  /**
   * Executes a request and returns a reader positioned at the return value.
   *
   * @throws RpcRemoteException for a {@code //EX} response
   * @throws RpcTransportException if the HTTP call fails
   */
  public SerializationStreamReader invoke(String relativePath, SerializationStreamWriter request) {
    RpcHttpRequest httpRequest = endpoint.httpRequest(relativePath, request);
    String response;
    try {
      response = transport.post(httpRequest);
    } catch (RpcRemoteException e) {
      throw e;
    } catch (Exception e) {
      throw new RpcTransportException("GWT-RPC call to " + httpRequest.url() + " failed", e);
    }
    return endpoint.decode(response);
  }

  public SerializationStreamReader decode(String responseBody) {
    return endpoint.decode(responseBody);
  }
}
