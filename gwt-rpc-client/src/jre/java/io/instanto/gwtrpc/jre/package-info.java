/**
 * GWT-RPC transports for the JVM, built on {@link java.net.http.HttpClient}.
 *
 * <p>They ask for gzip and decode it, as a browser does. Without an {@code Accept-Encoding} header
 * HTTP lets a server or proxy pick any coding, and Cloudflare (and Miniflare) then gzip answers
 * above about 130 bytes; a client that cannot decode them sees bytes it cannot read.
 */
@TargetPlatform(TargetPlatform.Kind.JVM)
package io.instanto.gwtrpc.jre;

import io.instanto.sarto.onejar.TargetPlatform;
