package io.instanto.gwtrpc;

/**
 * Sends one GWT-RPC request and returns the response body.
 *
 * <p>The interface is intentionally synchronous and tiny. A TeaVM implementation will wrap the
 * browser's asynchronous XHR/fetch API, while JVM tests can use {@code java.net.http.HttpClient}.
 * The protocol layer does not care which is used.
 */
public interface RpcTransport {

  /**
   * POSTs the request. The request already contains the {@code text/x-gwt-rpc} content type and the
   * GWT permutation headers.
   *
   * @return the complete response body, including the {@code //OK} or {@code //EX} prefix
   */
  String post(RpcHttpRequest request) throws Exception;
}
