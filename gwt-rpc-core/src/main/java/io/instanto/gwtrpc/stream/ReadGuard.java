package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.serializer.TypeSerializer;

/**
 * Approves each object type before {@link SerializationStreamReader} instantiates it. A server
 * installs one to enforce the serialization policy on request data.
 */
public interface ReadGuard {

  /**
   * @param typeSignature the type signature exactly as it appeared on the wire
   * @param serializer the serializer the registry resolved for it
   * @throws io.instanto.gwtrpc.SerializationException to refuse the type
   */
  void checkRead(String typeSignature, TypeSerializer<?> serializer);
}
