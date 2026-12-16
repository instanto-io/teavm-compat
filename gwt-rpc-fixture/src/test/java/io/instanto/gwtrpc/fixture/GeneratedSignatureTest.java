package io.instanto.gwtrpc.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gwt.user.server.rpc.impl.SerializabilityUtil;
import io.instanto.gwtrpc.IncompatibleRemoteServiceException;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.serializer.TypeSerializer;
import org.junit.jupiter.api.Test;

/**
 * The processor computes GWT's CRC32 serialization signatures at build time. They must equal what
 * GWT's server computes by reflection, or the generated server would refuse every request from a
 * real GWT client.
 */
class GeneratedSignatureTest {

  private final com.google.gwt.user.server.rpc.SerializationPolicy stockPolicy =
      TestPolicies.fixtureServerPolicy();

  private final SerializationRegistry registry = registry();

  @Test
  void dtoSignaturesMatchGwt() {
    assertSignature(EchoResult.class);
    assertSignature(Box.class);
  }

  @Test
  void enumSignaturesMatchGwt() {
    assertSignature(EchoKind.class);
  }

  @Test
  void objectArraySignaturesMatchGwt() {
    assertSignature(EchoResult[].class);
    assertSignature(EchoKind[].class);
    assertSignature(Integer[].class);
  }

  @Test
  void declaredExceptionSignatureMatchesGwt() {
    assertSignature(IllegalArgumentException.class);
  }

  @Test
  void incompatibleServiceSignatureMatchesGwt() {
    assertEquals(
        SerializabilityUtil.getSerializationSignature(
            com.google.gwt.user.client.rpc.IncompatibleRemoteServiceException.class, stockPolicy),
        IncompatibleRemoteServiceException.SIGNATURE);
  }

  private void assertSignature(Class<?> type) {
    TypeSerializer<?> serializer = registry.serializerForTypeName(type.getName());
    assertNotNull(serializer, "no serializer for " + type.getName());
    assertEquals(
        SerializabilityUtil.getSerializationSignature(type, stockPolicy),
        serializer.serializationSignature(),
        type.getName());
  }

  private static SerializationRegistry registry() {
    SerializationRegistry registry =
        SerializationRegistry.standard(
            SerializationPolicyLoader.parse(TestPolicies.fixturePolicyText()));
    EchoService_GwtRpcSerializers.register(registry);
    return registry;
  }
}
