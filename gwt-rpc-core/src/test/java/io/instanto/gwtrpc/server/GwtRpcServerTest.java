package io.instanto.gwtrpc.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.instanto.gwtrpc.IncompatibleRemoteServiceException;
import io.instanto.gwtrpc.RpcRemoteException;
import io.instanto.gwtrpc.SerializationException;
import io.instanto.gwtrpc.policy.SerializationPolicy;
import io.instanto.gwtrpc.policy.SerializationPolicyLoader;
import io.instanto.gwtrpc.serializer.BuiltinSerializers;
import io.instanto.gwtrpc.serializer.SerializationRegistry;
import io.instanto.gwtrpc.serializer.ThrowableSerializer;
import io.instanto.gwtrpc.stream.RequestPayload;
import io.instanto.gwtrpc.stream.ResponsePayload;
import io.instanto.gwtrpc.stream.SerializationStreamReader;
import io.instanto.gwtrpc.stream.SerializationStreamWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The server core without a servlet: a hand-written dispatcher stands in for a generated one. */
class GwtRpcServerTest {

  private static final String SERVICE = "com.example.Greeter";
  private static final String STRONG_NAME = "ABCDEF0123456789ABCDEF0123456789";

  private static final String POLICY =
      "@FinalFields, false\n"
          + "java.lang.String, true, true, true, true, java.lang.String/2004016611, 2004016611\n"
          + "java.util.ArrayList, true, true, true, true, java.util.ArrayList/4159755760,"
          + " 4159755760\n"
          + "java.lang.IllegalArgumentException, true, true, false, false,"
          + " java.lang.IllegalArgumentException/1755012560, 1755012560\n"
          + SERVICE
          + ", false, false, false, false, _, 1\n";

  private final SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
  private final GwtRpcServer server =
      new GwtRpcServer(
          (base, strongName) -> STRONG_NAME.equals(strongName) ? policy : null,
          new GreeterDispatcher());

  @Test
  void returnsValue() {
    GwtRpcResponse response = server.process(request("greet", "Ada"), "perm");
    assertEquals(200, response.status());
    assertEquals("//OK[1,[\"hello Ada\"],0,7]", response.body());
    assertEquals("hello Ada", decode(response.body()).readString());
  }

  @Test
  void returnsCollections() {
    SerializationStreamWriter out = newRequest();
    out.beginCall(SERVICE, "split", "java.lang.String");
    out.writeString("a b");
    GwtRpcResponse response = server.process(out.finish(), "perm");
    assertEquals(Arrays.asList("a", "b"), decode(response.body()).readObject());
  }

  @Test
  void returnsDeclaredException() {
    GwtRpcResponse response = server.process(request("greet", ""), "perm");
    assertEquals(200, response.status());
    RpcRemoteException failure =
        assertThrows(RpcRemoteException.class, () -> decode(response.body()));
    assertInstanceOf(IllegalArgumentException.class, failure.value());
    assertEquals("empty", ((Throwable) failure.value()).getMessage());
  }

  @Test
  void hidesUndeclaredException() {
    GwtRpcResponse response = server.process(request("greet", "boom"), "perm");
    assertEquals(500, response.status());
    assertEquals(GwtRpcResponse.GENERIC_FAILURE_MESSAGE, response.body());
    assertInstanceOf(IllegalStateException.class, response.failure().getCause());
  }

  @Test
  void refusesRequestsWithoutPermutation() {
    GwtRpcResponse response = server.process(request("greet", "Ada"), null);
    assertEquals(500, response.status());
    assertInstanceOf(SecurityException.class, response.failure());
  }

  @Test
  void reportsUnknownMethodAsIncompatible() {
    GwtRpcResponse response = server.process(request("wave", "Ada"), "perm");
    IncompatibleRemoteServiceException failure = incompatible(response);
    assertEquals(
        IncompatibleRemoteServiceException.outOfDate(
            "Could not locate requested method 'wave(java.lang.String)' in interface '"
                + SERVICE
                + "'"),
        failure.getMessage());
  }

  @Test
  void reportsUnknownPolicyAsIncompatible() {
    String body = request("greet", "Ada").replace(STRONG_NAME, "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF");
    assertTrue(
        incompatible(server.process(body, "perm")).getMessage().contains("No serialization"));
  }

  @Test
  void refusesTypesThePolicyDoesNotAllow() {
    SerializationStreamWriter out = newRequest();
    out.beginCall(SERVICE, "greetAll", "java.util.List");
    out.writeObject(new ArrayList<>(Arrays.asList("a")));
    String body = out.finish().replace("java.util.ArrayList/4159755760", "java.util.ArrayList/1");
    assertEquals(
        "Invalid type signature for java.util.ArrayList",
        incompatible(server.process(body, "perm")).getMessage());
  }

  @Test
  void requestPayloadUnquotesStrings() {
    SerializationStreamWriter out = newRequest();
    out.beginCall(SERVICE, "greet", "java.lang.String");
    out.writeString("a|b\\c\u0000é");
    RequestPayload payload = RequestPayload.parse(out.finish());
    SerializationStreamReader reader = new SerializationStreamReader(payload, null);
    assertEquals("http://localhost/app/", reader.readString());
    assertEquals(STRONG_NAME, reader.readString());
    assertEquals(SERVICE, reader.readString());
    assertEquals("greet", reader.readString());
    assertEquals(1, reader.readInt());
    assertEquals("java.lang.String", reader.readString());
    assertEquals("a|b\\c\u0000é", reader.readString());
    assertEquals(0, reader.remaining());
  }

  @Test
  void escapesResponseStringsLikeGwt() {
    assertEquals(
        "\"\\u003Ca\\u003E \\u0027x\\u0027 \\u0026 \\\"q\\\" \\\\ \\n \\u2028 \\u0000 é\"",
        SerializationStreamWriter.escapeResponseString("<a> 'x' & \"q\" \\ \n   \u0000 é"));
  }

  private static IncompatibleRemoteServiceException incompatible(GwtRpcResponse response) {
    assertEquals(200, response.status());
    RpcRemoteException failure =
        assertThrows(RpcRemoteException.class, () -> decode(response.body()));
    return assertInstanceOf(IncompatibleRemoteServiceException.class, failure.value());
  }

  private String request(String method, String argument) {
    SerializationStreamWriter out = newRequest();
    out.beginCall(SERVICE, method, "java.lang.String");
    out.writeString(argument);
    return out.finish();
  }

  private SerializationStreamWriter newRequest() {
    SerializationStreamWriter out =
        new SerializationStreamWriter(policy, SerializationRegistry.standard(policy));
    out.prepareToWrite("http://localhost/app/", STRONG_NAME);
    return out;
  }

  private static SerializationStreamReader decode(String body) {
    SerializationPolicy policy = SerializationPolicyLoader.parse(POLICY);
    SerializationRegistry registry = SerializationRegistry.standard(policy);
    if (!registry.knows("java.lang.IllegalArgumentException")) {
      registry.register(
          new ThrowableSerializer<>(
              "java.lang.IllegalArgumentException", IllegalArgumentException::new));
    }
    ResponsePayload payload = ResponsePayload.parse(body);
    SerializationStreamReader reader = new SerializationStreamReader(payload, registry);
    if (!payload.success()) {
      Object value = null;
      try {
        value = reader.readObject();
      } catch (SerializationException ignored) {
        // Surface the raw response below.
      }
      throw new RpcRemoteException(body, value);
    }
    return reader;
  }

  /** What gwt-rpc-codegen would generate for {@code Greeter}. */
  private static final class GreeterDispatcher implements RpcDispatcher {

    @Override
    public String serviceInterface() {
      return SERVICE;
    }

    @Override
    public void registerSerializers(SerializationRegistry registry) {
      if (!registry.knows("java.lang.IllegalArgumentException")) {
        registry.register(
            new ThrowableSerializer<>(
                "java.lang.IllegalArgumentException", IllegalArgumentException::new));
      }
      assertNull(registry.serializerForTypeName("com.example.Unknown"));
      assertTrue(registry.knows(new BuiltinSerializers.StringSerializer().typeName()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public RpcOutcome invoke(
        String methodName, String[] parameterTypes, SerializationStreamReader reader) {
      switch (RpcDispatcher.key(methodName, parameterTypes)) {
        case "greet(java.lang.String)":
          {
            String name = reader.readString();
            try {
              String result = greet(name);
              return RpcOutcome.returned(writer -> writer.writeString(result));
            } catch (Throwable caught) {
              return RpcOutcome.threw(caught, caught instanceof IllegalArgumentException);
            }
          }
        case "split(java.lang.String)":
          {
            String value = reader.readString();
            List<String> result = new ArrayList<>(Arrays.asList(value.split(" ")));
            return RpcOutcome.returned(writer -> writer.writeObject(result));
          }
        case "greetAll(java.util.List)":
          {
            List<String> names = (List<String>) reader.readObject();
            return RpcOutcome.returned(writer -> writer.writeInt(names.size()));
          }
        default:
          return null;
      }
    }

    private static String greet(String name) {
      if (name.isEmpty()) {
        throw new IllegalArgumentException("empty");
      }
      if (name.equals("boom")) {
        throw new IllegalStateException("boom");
      }
      return "hello " + name;
    }
  }
}
