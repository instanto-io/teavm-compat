package io.instanto.gwtrpc.policy;

import io.instanto.gwtrpc.SerializationException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parses the {@code .gwt.rpc} file emitted by the GWT compiler.
 *
 * <p>The format is line based and comma separated. Each ordinary line is:
 *
 * <pre>
 * binaryTypeName, fieldSerializable, instantiable, fieldDeserializable,
 *     instantiableOnServer, typeId, signature
 * </pre>
 *
 * <p>A two-column legacy form also exists. Metadata lines start with {@code @}, for example
 * {@code @FinalFields, false}. The policy is a build-time artifact; parsing it at runtime is only
 * needed when the application prefers to ship the original file.
 */
public final class SerializationPolicyLoader {

  public static final String CLIENT_FIELDS_KEYWORD = "@ClientFields";
  public static final String FINAL_FIELDS_KEYWORD = "@FinalFields";

  private SerializationPolicyLoader() {}

  public static SerializationPolicy parse(String text) {
    try {
      return load(new StringReader(text));
    } catch (IOException impossible) {
      throw new AssertionError(impossible);
    }
  }

  public static SerializationPolicy load(Reader source) throws IOException {
    Map<String, TypePolicy> byName = new LinkedHashMap<>();
    Map<String, TypePolicy> bySignature = new LinkedHashMap<>();
    boolean serializeFinalFields = false;

    BufferedReader reader = new BufferedReader(source);
    String line;
    int lineNumber = 0;
    while ((line = reader.readLine()) != null) {
      lineNumber++;
      if (lineNumber == 1 && line.startsWith("\uFEFF")) {
        line = line.substring(1);
      }
      line = line.trim();
      if (line.isEmpty()) {
        continue;
      }

      String[] components = line.split(",", -1);
      for (int i = 0; i < components.length; i++) {
        components[i] = components[i].trim();
      }

      if (CLIENT_FIELDS_KEYWORD.equals(components[0])) {
        // Server-only fields on enhanced classes. A TeaVM client has no
        // enhanced classes, so the list can be ignored.
        continue;
      }
      if (FINAL_FIELDS_KEYWORD.equals(components[0])) {
        if (components.length < 2) {
          throw formatError(lineNumber, line);
        }
        serializeFinalFields = Boolean.parseBoolean(components[1]);
        continue;
      }

      TypePolicy policy;
      if (components.length == 2) {
        String typeName = requireComponent(components[0], lineNumber, line);
        boolean instantiable =
            Boolean.parseBoolean(requireComponent(components[1], lineNumber, line));
        policy = new TypePolicy(typeName, true, instantiable, true, instantiable, typeName, null);
      } else if (components.length == 7) {
        String typeName = requireComponent(components[0], lineNumber, line);
        boolean fieldSerializable =
            Boolean.parseBoolean(requireComponent(components[1], lineNumber, line));
        boolean instantiable =
            Boolean.parseBoolean(requireComponent(components[2], lineNumber, line));
        boolean fieldDeserializable =
            Boolean.parseBoolean(requireComponent(components[3], lineNumber, line));
        boolean instantiableOnServer =
            Boolean.parseBoolean(requireComponent(components[4], lineNumber, line));
        String typeId = requireComponent(components[5], lineNumber, line);
        String signature = requireComponent(components[6], lineNumber, line);
        policy =
            new TypePolicy(
                typeName,
                fieldSerializable,
                instantiable,
                fieldDeserializable,
                instantiableOnServer,
                typeId,
                signature);
      } else {
        throw formatError(lineNumber, line);
      }

      TypePolicy previous = byName.put(policy.typeName(), policy);
      if (previous != null) {
        throw new SerializationException(
            "Duplicate type '" + policy.typeName() + "' on line " + lineNumber);
      }

      if (policy.isServiceInterface()) {
        addSignature(bySignature, policy.typeName() + "/" + policy.signature(), policy, lineNumber);
      } else if (policy.signature() == null) {
        addSignature(bySignature, policy.typeName(), policy, lineNumber);
      } else {
        addSignature(bySignature, policy.typeId(), policy, lineNumber);
        addSignature(bySignature, policy.typeName() + "/" + policy.signature(), policy, lineNumber);
      }
    }

    return new SerializationPolicy(byName, bySignature, serializeFinalFields);
  }

  private static void addSignature(
      Map<String, TypePolicy> bySignature, String signature, TypePolicy policy, int lineNumber) {
    TypePolicy previous = bySignature.put(signature, policy);
    if (previous != null && previous != policy) {
      throw new SerializationException(
          "Duplicate type signature '" + signature + "' on line " + lineNumber);
    }
  }

  private static String requireComponent(String value, int lineNumber, String line) {
    if (value.isEmpty()) {
      throw formatError(lineNumber, line);
    }
    return value;
  }

  private static SerializationException formatError(int lineNumber, String line) {
    return new SerializationException(
        "Invalid serialization policy line " + lineNumber + ": " + line);
  }
}
