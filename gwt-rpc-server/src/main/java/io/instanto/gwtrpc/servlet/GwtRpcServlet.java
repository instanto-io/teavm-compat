package io.instanto.gwtrpc.servlet;

import io.instanto.gwtrpc.server.GwtRpcResponse;
import io.instanto.gwtrpc.server.GwtRpcServer;
import io.instanto.gwtrpc.server.RpcDispatcher;
import io.instanto.gwtrpc.server.SerializationPolicyProvider;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;

/**
 * A GWT-RPC endpoint that calls generated {@link RpcDispatcher}s instead of using reflection, so
 * the same class runs in a JVM servlet container and on a TeaVM servlet host.
 *
 * <p>It speaks the protocol of GWT's {@code RemoteServiceServlet}: the same request checks
 * (permutation header, {@code text/x-gwt-rpc} content type, UTF-8), the same responses (gzip above
 * 256 characters when the client accepts it, {@code Content-Disposition: attachment}) and the same
 * error handling.
 *
 * <pre>
 * public class EchoServlet extends GwtRpcServlet {
 *   public EchoServlet() {
 *     super(new EchoService_GwtRpcDispatcher(new EchoServiceBean()));
 *   }
 * }
 * </pre>
 *
 * <p>By default policies are loaded from the web application through {@link
 * ServletContextPolicyProvider}; pass a {@link SerializationPolicyProvider} to load them elsewhere.
 */
public class GwtRpcServlet extends HttpServlet {

  private static final long serialVersionUID = 1L;

  private static final String GWT_RPC_CONTENT_TYPE = "text/x-gwt-rpc";
  private static final String UTF_8 = "UTF-8";
  private static final int UNCOMPRESSED_BYTE_SIZE_LIMIT = 256;

  private final transient RpcDispatcher[] dispatchers;
  private transient SerializationPolicyProvider policies;
  private transient GwtRpcServer server;

  /** Serves {@code dispatchers} with policies from the web application. */
  public GwtRpcServlet(RpcDispatcher... dispatchers) {
    this(null, dispatchers);
  }

  /** Serves {@code dispatchers} with policies from {@code policies}. */
  public GwtRpcServlet(SerializationPolicyProvider policies, RpcDispatcher... dispatchers) {
    this.policies = policies;
    this.dispatchers = dispatchers.clone();
  }

  @Override
  public void init() throws ServletException {
    if (policies == null) {
      policies = new ServletContextPolicyProvider(getServletContext());
    }
    server = new GwtRpcServer(policies, dispatchers);
  }

  @Override
  protected void doPost(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    GwtRpcResponse result;
    try {
      String body = readContent(request);
      result = server.process(body, request.getHeader(GwtRpcServer.PERMUTATION_HEADER));
    } catch (ServletException | IOException | RuntimeException e) {
      writeUnexpectedFailure(response, e);
      return;
    }

    if (result.status() != 200) {
      writeUnexpectedFailure(response, result.failure());
      return;
    }
    if (result.failure() != null) {
      log(
          "An IncompatibleRemoteServiceException was thrown while processing this call.",
          result.failure());
    }

    byte[] bytes = result.body().getBytes(StandardCharsets.UTF_8);
    if (acceptsGzip(request) && shouldCompressResponse(request, result.body())) {
      ByteArrayOutputStream compressed = new ByteArrayOutputStream(bytes.length);
      try (GZIPOutputStream gzip = new GZIPOutputStream(compressed)) {
        gzip.write(bytes);
      }
      bytes = compressed.toByteArray();
      response.setHeader("Content-Encoding", "gzip");
    }
    response.setContentLength(bytes.length);
    response.setContentType(result.contentType());
    response.setStatus(HttpServletResponse.SC_OK);
    response.setHeader("Content-Disposition", "attachment");
    try (OutputStream out = response.getOutputStream()) {
      out.write(bytes);
    }
  }

  /**
   * Whether to gzip a response for a client that accepts it. GWT compresses responses above 256
   * bytes (counting two bytes per character); a host without {@code java.util.zip} can override
   * this to return {@code false}.
   */
  protected boolean shouldCompressResponse(HttpServletRequest request, String responseBody) {
    return responseBody.length() * 2 > UNCOMPRESSED_BYTE_SIZE_LIMIT;
  }

  private void writeUnexpectedFailure(HttpServletResponse response, Throwable failure)
      throws IOException {
    log("Exception while dispatching incoming RPC call", failure);
    if (response.isCommitted()) {
      return;
    }
    response.reset();
    response.setContentType(GwtRpcResponse.TEXT_CONTENT_TYPE);
    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    try (OutputStream out = response.getOutputStream()) {
      out.write(GwtRpcResponse.GENERIC_FAILURE_MESSAGE.getBytes(StandardCharsets.UTF_8));
    }
  }

  private static String readContent(HttpServletRequest request)
      throws IOException, ServletException {
    String contentType = request.getContentType();
    if (contentType == null
        || !contentType.toLowerCase(Locale.ROOT).startsWith(GWT_RPC_CONTENT_TYPE)) {
      throw new ServletException(
          "Content-Type was '"
              + (contentType == null ? "(null)" : contentType.toLowerCase(Locale.ROOT))
              + "'. Expected '"
              + GWT_RPC_CONTENT_TYPE
              + "'.");
    }
    String encoding = request.getCharacterEncoding();
    if (encoding == null || !encoding.toLowerCase(Locale.ROOT).contains("utf-8")) {
      throw new ServletException(
          "Character Encoding is '"
              + (encoding == null ? "(null)" : encoding)
              + "'.  Expected '"
              + UTF_8
              + "'");
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
    byte[] buffer = new byte[4096];
    try (InputStream in = request.getInputStream()) {
      int count;
      while ((count = in.read(buffer)) != -1) {
        out.write(buffer, 0, count);
      }
    }
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  private static boolean acceptsGzip(HttpServletRequest request) {
    String acceptEncoding = request.getHeader("Accept-Encoding");
    return acceptEncoding != null && acceptEncoding.contains("gzip");
  }
}
