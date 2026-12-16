package io.instanto.gwtrpc.stream;

import java.util.List;

/**
 * Tokens and string table of one GWT-RPC stream, as read by {@link SerializationStreamReader}.
 *
 * <p>The reader pops values from the end of {@link #values()}, which is how GWT's JavaScript client
 * reads a response. A request payload, which is written front-to-back, stores its values reversed
 * so the same reader serves both directions.
 */
public interface StreamPayload {

  /** Value tokens; the next value to read is the last element. */
  List<String> values();

  /** The string table; wire index {@code n} is element {@code n - 1}. */
  List<String> strings();

  /** The stream flags ({@code FLAG_ELIDE_TYPE_NAMES}, {@code FLAG_RPC_TOKEN_INCLUDED}). */
  int flags();

  /** The stream version. */
  int version();
}
