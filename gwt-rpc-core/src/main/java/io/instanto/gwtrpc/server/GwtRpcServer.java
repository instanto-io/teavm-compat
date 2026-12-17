package io.instanto.gwtrpc.server;

import io.instanto.gwtrpc.GwtRpcException;
import io.instanto.gwtrpc.IncompatibleRemoteServiceException;
import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.TypePolicy;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.serializer.TypeSerializer;
import io.instanto.gwtrpc.stream.IncompatibleStreamException;
import io.instanto.gwtrpc.stream.ReadGuard;
import io.instanto.gwtrpc.stream.RequestPayload;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A reflection-free GWT-RPC server: the protocol half of GWT's {@code RemoteServiceServlet},
 * without the servlet.
 *
 * <p>It reads a request body, finds the generated {@link RpcDispatcher} for the service interface
 * the request names, checks every type against the request's serialization policy, calls the
 * implementation directly and encodes the response. Error handling follows GWT's server: a request
 * it cannot read gets a {@code //EX} {@code IncompatibleRemoteServiceException}, a declared
 * exception gets a {@code //EX} with that exception, and anything else gets status 500 with GWT's
 * generic message.
 *
 * <p>Hosts adapt it to HTTP: a servlet ({@code gwt-rpc-server}'s {@code GwtRpcServlet}) or any
 * other handler that can read a body and a header.
 */
public final class GwtRpcServer {

  /** Request header a GWT 2.11+ client always sends; requests without it are refused (XSRF). */
  public static final String PERMUTATION_HEADER = "X-GWT-Permutation";

  private final SerializationPolicyProvider policies;
  private final Map<String, RpcDispatcher> dispatchers = new LinkedHashMap<>();
  private final Map<SerializationPolicy, SerializationRegistry> registries = new HashMap<>();

  public GwtRpcServer(SerializationPolicyProvider policies, RpcDispatcher... dispatchers) {
    if (policies == null) {
      throw new NullPointerException("policies");
    }
    this.policies = policies;
    for (RpcDispatcher dispatcher : dispatchers) {
      RpcDispatcher previous = this.dispatchers.put(dispatcher.serviceInterface(), dispatcher);
      if (previous != null) {
        throw new IllegalArgumentException("Two dispatchers for " + dispatcher.serviceInterface());
      }
    }
  }

  /**
   * Handles one call.
   *
   * @param body the request body, decoded as UTF-8
   * @param permutationStrongName the {@value #PERMUTATION_HEADER} header, or {@code null}
   */
  public GwtRpcResponse process(String body, String permutationStrongName) {
    if (permutationStrongName == null) {
      return GwtRpcResponse.unexpected(
          new SecurityException("Blocked request without GWT permutation header (XSRF attack?)"));
    }
    try {
      return processCall(body);
    } catch (IncompatibleRemoteServiceException e) {
      return GwtRpcResponse.incompatible(encodeIncompatible(e.getMessage()), e);
    } catch (RuntimeException e) {
      return GwtRpcResponse.unexpected(e);
    }
  }

  private GwtRpcResponse processCall(String body) {
    Call call = decode(body);
    RpcOutcome outcome;
    try {
      outcome = call.dispatcher.invoke(call.methodName, call.parameterTypes, call.reader);
    } catch (SerializationException | ClassCastException e) {
      // Parameter decoding failed: GWT reports this as an incompatible request.
      throw new IncompatibleRemoteServiceException(String.valueOf(e.getMessage()), e);
    }
    if (outcome == null) {
      throw new IncompatibleRemoteServiceException(
          IncompatibleRemoteServiceException.outOfDate(methodNotFound(call)));
    }

    SerializationStreamWriter out =
        SerializationStreamWriter.forResponse(call.policy, call.registry, call.flags);
    if (outcome.isReturn()) {
      outcome.value().write(out);
      return GwtRpcResponse.ok(out.finishResponse(true));
    }
    if (!outcome.declared()) {
      throw new GwtRpcException(
          "Service method '"
              + describe(call)
              + "' threw an unexpected exception: "
              + outcome.thrown(),
          outcome.thrown());
    }
    out.writeObject(outcome.thrown());
    return GwtRpcResponse.ok(out.finishResponse(false));
  }

  private Call decode(String body) {
    try {
      RequestPayload payload;
      try {
        payload = RequestPayload.parse(body);
      } catch (IncompatibleStreamException e) {
        throw new IncompatibleRemoteServiceException(
            IncompatibleRemoteServiceException.outOfDate(e.getMessage()));
      }
      boolean elided = payload.hasFlags(RequestPayload.FLAG_ELIDE_TYPE_NAMES);

      // The header strings name the policy, so they are read before the registry exists.
      String moduleBaseUrl = headerString(payload, 0);
      String strongName = headerString(payload, 1);
      if (strongName != null && !isValidStrongName(strongName)) {
        throw new SerializationException(
            "GWT-RPC request is invalid because the strong name contains invalid characters");
      }
      SerializationPolicy policy = policies.policy(moduleBaseUrl, strongName);
      if (policy == null) {
        throw new SerializationException(
            "No serialization policy '"
                + strongName
                + "' for module '"
                + moduleBaseUrl
                + "'; is the .gwt.rpc file part of this deployment?");
      }
      SerializationRegistry registry = registry(policy);
      SerializationStreamReader reader =
          new SerializationStreamReader(payload, registry, new PolicyGuard(policy, elided));
      reader.readString();
      reader.readString();

      if (payload.hasFlags(RequestPayload.FLAG_RPC_TOKEN_INCLUDED)) {
        // GWT's XsrfProtectedServiceServlet validates this token; plain servlets ignore it.
        reader.readObject();
      }

      String serviceName = deobfuscate(policy, elided, reader.readString());
      RpcDispatcher dispatcher = dispatchers.get(serviceName);
      if (dispatcher == null) {
        throw new IncompatibleRemoteServiceException(
            IncompatibleRemoteServiceException.outOfDate(
                "Blocked attempt to access interface '"
                    + serviceName
                    + "', which is not implemented by this server; this is either"
                    + " misconfiguration or a hack attempt"));
      }

      String methodName = reader.readString();
      int parameterCount = reader.readInt();
      if (parameterCount < 0 || parameterCount > reader.remaining()) {
        throw new IncompatibleRemoteServiceException(
            IncompatibleRemoteServiceException.outOfDate("Invalid number of parameters"));
      }
      String[] parameterTypes = new String[parameterCount];
      for (int i = 0; i < parameterCount; i++) {
        parameterTypes[i] = deobfuscate(policy, elided, reader.readString());
      }
      return new Call(
          policy,
          registry,
          payload.flags(),
          serviceName,
          dispatcher,
          methodName,
          parameterTypes,
          reader);
    } catch (IncompatibleRemoteServiceException e) {
      throw e;
    } catch (SerializationException e) {
      throw new IncompatibleRemoteServiceException(e.getMessage(), e);
    }
  }

  private synchronized SerializationRegistry registry(SerializationPolicy policy) {
    SerializationRegistry registry = registries.get(policy);
    if (registry == null) {
      registry = SerializationRegistry.standard(policy);
      for (RpcDispatcher dispatcher : dispatchers.values()) {
        dispatcher.registerSerializers(registry);
      }
      registries.put(policy, registry);
    }
    return registry;
  }

  /** The {@code //EX} body GWT sends for a request it cannot read. */
  static String encodeIncompatible(String message) {
    SerializationStreamWriter out = SerializationStreamWriter.forResponse(null, null, 0);
    out.writeString(
        IncompatibleRemoteServiceException.TYPE_NAME
            + "/"
            + IncompatibleRemoteServiceException.SIGNATURE);
    out.writeString(message);
    return out.finishResponse(false);
  }

  private static String headerString(RequestPayload payload, int position) {
    java.util.List<String> values = payload.values();
    if (values.size() <= position) {
      throw new SerializationException("Too few tokens in RPC request");
    }
    String token = values.get(values.size() - 1 - position);
    int index;
    try {
      index = Integer.parseInt(token);
    } catch (NumberFormatException e) {
      throw new SerializationException("Invalid int token '" + token + "'", e);
    }
    if (index == 0) {
      return null;
    }
    if (index < 0 || index > payload.strings().size()) {
      throw new SerializationException(
          "String table index " + index + " is outside 1.." + payload.strings().size());
    }
    return payload.strings().get(index - 1);
  }

  private static String deobfuscate(SerializationPolicy policy, boolean elided, String name) {
    if (name == null) {
      return null;
    }
    if (elided) {
      TypePolicy entry = policy.forEncodedSignature(name);
      return entry == null ? name : entry.typeName();
    }
    int slash = name.indexOf('/');
    return slash < 0 ? name : name.substring(0, slash);
  }

  private static boolean isValidStrongName(String strongName) {
    if (strongName.isEmpty()) {
      return false;
    }
    for (int i = 0; i < strongName.length(); i++) {
      char ch = strongName.charAt(i);
      if (!((ch >= 'a' && ch <= 'z')
          || (ch >= 'A' && ch <= 'Z')
          || (ch >= '0' && ch <= '9')
          || ch == '_')) {
        return false;
      }
    }
    return true;
  }

  private static String methodNotFound(Call call) {
    StringBuilder out = new StringBuilder("Could not locate requested method '");
    out.append(call.methodName).append('(');
    for (int i = 0; i < call.parameterTypes.length; i++) {
      if (i > 0) {
        out.append(", ");
      }
      out.append(printTypeName(call.parameterTypes[i]));
    }
    return out.append(")' in interface '")
        .append(call.serviceName.replace('$', '.'))
        .append('\'')
        .toString();
  }

  private static String describe(Call call) {
    StringBuilder out = new StringBuilder(call.serviceName.replace('$', '.'));
    out.append('.').append(call.methodName).append('(');
    for (int i = 0; i < call.parameterTypes.length; i++) {
      if (i > 0) {
        out.append(',');
      }
      out.append(printTypeName(call.parameterTypes[i]));
    }
    return out.append(')').toString();
  }

  /** Prints a wire type name ({@code I}, {@code [Ljava.lang.String;}) the way Java source does. */
  static String printTypeName(String wireName) {
    if (wireName == null) {
      return "null";
    }
    if (wireName.startsWith("[")) {
      String component = wireName.substring(1);
      if (component.startsWith("L") && component.endsWith(";")) {
        component = component.substring(1, component.length() - 1);
      }
      return printTypeName(component) + "[]";
    }
    switch (wireName) {
      case "Z":
        return "boolean";
      case "B":
        return "byte";
      case "C":
        return "char";
      case "D":
        return "double";
      case "F":
        return "float";
      case "I":
        return "int";
      case "J":
        return "long";
      case "S":
        return "short";
      default:
        return wireName.replace('$', '.');
    }
  }

  /**
   * Applies the policy to every object a request carries, as GWT's {@code
   * ServerSerializationStreamReader} does: the type must be instantiable on the server, and its CRC
   * signature must match the one the server would compute.
   */
  private static final class PolicyGuard implements ReadGuard {

    private final SerializationPolicy policy;
    private final boolean elided;

    PolicyGuard(SerializationPolicy policy, boolean elided) {
      this.policy = policy;
      this.elided = elided;
    }

    @Override
    public void checkRead(String typeSignature, TypeSerializer<?> serializer) {
      TypePolicy entry;
      if (elided) {
        entry = policy.forEncodedSignature(typeSignature);
      } else {
        int slash = typeSignature.lastIndexOf('/');
        String typeName = slash < 0 ? typeSignature : typeSignature.substring(0, slash);
        String clientSignature = slash < 0 ? "" : typeSignature.substring(slash + 1);
        if (clientSignature.isEmpty()) {
          throw new SerializationException("Missing type signature for " + typeName);
        }
        entry = policy.type(typeName);
        String serverSignature = serializer.serializationSignature();
        if (serverSignature == null || policy.serializeFinalFields()) {
          serverSignature = entry == null ? null : entry.signature();
        }
        if (serverSignature != null && !serverSignature.equals(clientSignature)) {
          throw new SerializationException("Invalid type signature for " + typeName);
        }
      }
      if (entry == null || !entry.instantiableOnServer()) {
        throw new SerializationException(
            "Type '"
                + serializer.typeName()
                + "' was not included in the set of types which can be deserialized by this"
                + " SerializationPolicy or its Class object could not be loaded. For security"
                + " purposes, this type will not be deserialized.");
      }
    }
  }

  private static final class Call {
    final SerializationPolicy policy;
    final SerializationRegistry registry;
    final int flags;
    final String serviceName;
    final RpcDispatcher dispatcher;
    final String methodName;
    final String[] parameterTypes;
    final SerializationStreamReader reader;

    Call(
        SerializationPolicy policy,
        SerializationRegistry registry,
        int flags,
        String serviceName,
        RpcDispatcher dispatcher,
        String methodName,
        String[] parameterTypes,
        SerializationStreamReader reader) {
      this.policy = policy;
      this.registry = registry;
      this.flags = flags;
      this.serviceName = serviceName;
      this.dispatcher = dispatcher;
      this.methodName = methodName;
      this.parameterTypes = parameterTypes;
      this.reader = reader;
    }
  }
}
