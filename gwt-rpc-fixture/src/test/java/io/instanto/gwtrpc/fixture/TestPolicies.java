package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.server.rpc.SerializationPolicyLoader;
import com.google.gwt.user.server.rpc.impl.SerializabilityUtil;
import com.google.gwt.user.server.rpc.impl.StandardSerializationPolicy;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates a real {@code .gwt.rpc}-format policy for the JVM fixture.
 *
 * <p>In a production build the GWT compiler emits this file. For a fixture we compute the same
 * CRC32 signatures with GWT's own server utility and write the same columns, so the client and the
 * real {@code RemoteServiceServlet} agree on every type.
 */
public final class TestPolicies {

  public static final Set<Class<?>> FIXTURE_TYPES = fixtureTypes();

  private TestPolicies() {}

  public static String fixturePolicyText() {
    return policyText(FIXTURE_TYPES, EchoService.class);
  }

  /**
   * The fixture policy with {@code java.util.ArrayList} allowed only from server to client, so a
   * request that carries one must be refused.
   */
  public static String restrictedPolicyText() {
    String text = fixturePolicyText();
    String allowed = "java.util.ArrayList, true, true, true, true, ";
    if (!text.contains(allowed)) {
      throw new AssertionError("Fixture policy has no ArrayList line");
    }
    return text.replace(allowed, "java.util.ArrayList, true, true, false, false, ");
  }

  public static com.google.gwt.user.server.rpc.SerializationPolicy fixtureServerPolicy() {
    return loadServerPolicy(fixturePolicyText());
  }

  public static com.google.gwt.user.server.rpc.SerializationPolicy loadServerPolicy(String text) {
    try {
      List<ClassNotFoundException> missing = new ArrayList<>();
      com.google.gwt.user.server.rpc.SerializationPolicy policy =
          SerializationPolicyLoader.loadFromStream(
              new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), missing);
      if (!missing.isEmpty()) {
        throw new AssertionError("Policy references missing classes: " + missing);
      }
      return policy;
    } catch (Exception e) {
      throw new AssertionError("Could not load generated policy", e);
    }
  }

  public static String policyText(Set<Class<?>> serializableTypes, Class<?>... serviceInterfaces) {
    Map<Class<?>, Boolean> whitelist = new LinkedHashMap<>();
    for (Class<?> type : serializableTypes) {
      whitelist.put(type, Boolean.TRUE);
    }
    for (Class<?> service : serviceInterfaces) {
      whitelist.put(service, Boolean.FALSE);
    }

    StandardSerializationPolicy bootstrap =
        new StandardSerializationPolicy(whitelist, whitelist, new LinkedHashMap<>());

    StringBuilder out = new StringBuilder();
    out.append("@FinalFields, false\n");
    for (Class<?> type : serializableTypes) {
      String signature = SerializabilityUtil.getSerializationSignature(type, bootstrap);
      out.append(type.getName())
          .append(", true, true, true, true, ")
          .append(type.getName())
          .append('/')
          .append(signature)
          .append(", ")
          .append(signature)
          .append('\n');
    }
    for (Class<?> service : serviceInterfaces) {
      String signature = SerializabilityUtil.getSerializationSignature(service, bootstrap);
      out.append(service.getName())
          .append(", false, false, false, false, _, ")
          .append(signature)
          .append('\n');
    }
    return out.toString();
  }

  private static Set<Class<?>> fixtureTypes() {
    Set<Class<?>> types = new LinkedHashSet<>();
    types.add(EchoResult.class);
    types.add(EchoResult[].class);
    types.add(Box.class);
    types.add(EchoKind.class);
    types.add(EchoKind[].class);
    types.add(String.class);
    types.add(String[].class);
    types.add(Integer[].class);
    types.add(java.util.ArrayList.class);
    types.add(java.util.LinkedList.class);
    types.add(java.util.HashMap.class);
    types.add(java.util.LinkedHashMap.class);
    types.add(java.util.HashSet.class);
    types.add(java.util.LinkedHashSet.class);
    types.add(java.util.TreeMap.class);
    types.add(java.util.TreeSet.class);
    types.add(Integer.class);
    types.add(Boolean.class);
    types.add(Double.class);
    types.add(Long.class);
    types.add(java.util.Date.class);
    types.add(IllegalArgumentException.class);
    types.add(Exception.class);
    types.add(RuntimeException.class);
    types.add(Throwable.class);
    return types;
  }
}
