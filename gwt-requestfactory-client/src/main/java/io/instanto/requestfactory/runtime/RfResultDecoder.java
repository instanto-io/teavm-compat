package io.instanto.requestfactory.runtime;

import io.instanto.requestfactory.client.RfResponse;

/** Decodes one invocation result after the returned operations are applied. */
public interface RfResultDecoder<T> {
  T decode(RfResponse response, int index, RfCodec.Decoded decoded, RfCodec codec);
}
