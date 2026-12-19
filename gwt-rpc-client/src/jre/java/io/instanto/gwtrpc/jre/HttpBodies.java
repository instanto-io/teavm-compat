package io.instanto.gwtrpc.jre;

import io.instanto.gwtrpc.RpcTransportException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnsupportedCharsetException;
import java.util.Locale;
import java.util.zip.GZIPInputStream;

/** Shared request and response handling for the HttpClient transports. */
final class HttpBodies {
  static final String ACCEPT_ENCODING = "gzip";
  private static final int EXCERPT = 200;

  private HttpBodies() {}

  /** Asks for gzip unless the caller chose its own codings. */
  static void acceptGzip(HttpRequest.Builder builder, boolean callerChose) {
    if (!callerChose) {
      builder.header("Accept-Encoding", ACCEPT_ENCODING);
    }
  }

  /**
   * Returns the decoded text of a 2xx response, or throws an {@link RpcTransportException} naming
   * the status and URL, followed by the start of the response body.
   */
  static String text(HttpResponse<byte[]> response, String what) {
    int status = response.statusCode();
    if (status < 200 || status >= 300) {
      throw new RpcTransportException("HTTP " + status + " " + what + excerpt(response));
    }
    return decode(response, what);
  }

  /** The start of a failure body, which for GWT-RPC is the server's short error text. */
  private static String excerpt(HttpResponse<byte[]> response) {
    String body;
    try {
      body = decode(response, "").strip();
    } catch (RuntimeException undecodable) {
      return "";
    }
    if (body.isEmpty()) {
      return "";
    }
    return ": " + (body.length() > EXCERPT ? body.substring(0, EXCERPT) + "..." : body);
  }

  private static String decode(HttpResponse<byte[]> response, String what) {
    byte[] body = response.body();
    String coding =
        response.headers().firstValue("Content-Encoding").orElse("identity").trim().toLowerCase(Locale.ROOT);
    try {
      byte[] decoded =
          switch (coding) {
            case "identity", "" -> body;
            case "gzip", "x-gzip" -> gunzip(body);
            default ->
                throw new RpcTransportException(
                    "Unsupported Content-Encoding " + coding + " " + what);
          };
      return new String(decoded, charset(response));
    } catch (IOException invalid) {
      throw new RpcTransportException("Could not decode the " + coding + " body " + what, invalid);
    }
  }

  private static byte[] gunzip(byte[] body) throws IOException {
    try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(body))) {
      return in.readAllBytes();
    }
  }

  private static Charset charset(HttpResponse<?> response) {
    String type = response.headers().firstValue("Content-Type").orElse("");
    for (String parameter : type.split(";")) {
      String trimmed = parameter.trim();
      if (trimmed.regionMatches(true, 0, "charset=", 0, 8)) {
        String name = trimmed.substring(8).replace("\"", "").trim();
        try {
          return Charset.forName(name);
        } catch (IllegalCharsetNameException | UnsupportedCharsetException unknown) {
          return StandardCharsets.UTF_8;
        }
      }
    }
    return StandardCharsets.UTF_8;
  }
}
