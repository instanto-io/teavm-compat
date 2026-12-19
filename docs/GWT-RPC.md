# GWT-RPC for TeaVM

A wire-compatible GWT-RPC v7 client runtime for TeaVM. It talks to an
existing GWT `RemoteServiceServlet` deployment; the server does not change.

This stack is standalone: it does not require Verrai, sarto-invoke or any
particular UI framework. It can be used from a plain GWT codebase compiled by
TeaVM, from a new TeaVM application, or from a JVM test.

| Module | Purpose |
| --- | --- |
| `gwt-rpc-core` | Pure Java protocol: policy parsing, request writer, response reader, JDK serializers, strong-name discovery |
| `gwt-rpc-codegen` | Annotation processor: generates non-reflective `TypeSerializer`s and a server `<Service>_GwtRpcDispatcher` from `@RemoteServiceRelativePath` interfaces |
| `gwt-rpc-server` | Reflection-free `jakarta.servlet` `GwtRpcServlet` over the generated dispatchers; see [GWT-SERVER.md](GWT-SERVER.md) |
| `gwt-rpc-fixture` | Stock `RemoteServiceServlet` and generated `GwtRpcServlet` side by side on Jetty 12, plus wire and parity tests |
| `gwt-rpc-client` | Transports and discovery in one JAR: async XHR for TeaVM, `HttpClient` (with gzip) for the JVM |

The Sarto/Verrai `Caller` adapter is intentionally not part of this repo. It is
a framework integration, not a GWT compatibility concern; keep it in the Verrai
or Sarto integration layer.

## Status

Proven end to end against a real GWT 2.13.1 `RemoteServiceServlet` running on
Jetty, and against a policy file captured from a real deployed GWT 2.8
application. Covered:

- Request encoding with the exact GWT v7 header, string table and separators.
- Response decoding for `//OK` and `//EX`, versions 7 and 8.
- Scalars, boxed types, `String`, `char`, `long` (base64), `Date`, enums.
- Primitive arrays, `String[]`, `Object[]`, typed object arrays, nested arrays.
- `ArrayList`, `LinkedList`, `HashSet`, `LinkedHashSet`, `TreeSet`,
  `HashMap`, `LinkedHashMap`, `TreeMap`.
- DTO field serialization in GWT's canonical order, including generated
  serializers and polymorphic object references.
- Strong-name extraction from compiled permutation JavaScript.
- The `X-GWT-Permutation` header that GWT 2.11+ requires.
- Real exception responses (declared unchecked exceptions, plus built-in
  `ThrowableSerializer`s for common JDK exception types).
- Verrai `Caller` capture through a generated `_VerraiStub` returning a
  `Promise` to `InvocationCapture`.

Not covered yet:

- Custom `CustomFieldSerializer` implementations.
- `EnumMap`, `IdentityHashMap`, `Vector`, `java.sql.*` dates, and other JDK
  types outside `BuiltinSerializers`; the processor warns when a DTO field uses
  one. Register a custom `TypeSerializer` for those types.
- Multi-dimensional primitive arrays.
- Superclass fields through non-generated JDK classes.
- DTO final fields under a policy that declares `@FinalFields, true`. The
  processor follows the GWT default (final fields omitted) and emits a warning
  for each omitted final field; TeaVM cannot assign final fields without
  reflection, so such DTOs need a hand-written serializer.
- Cloud GWT client exception classes (`com.google.gwt.user.client.rpc.*`) in
  `//EX` responses unless the service declares them or a `ThrowableSerializer`
  is registered.
- RequestFactory (a separate protocol; see below).
- A production Verrai producer that resolves the endpoint configuration and
  injects the `_VerraiStub`.

Response parsing rejects trailing content and malformed envelopes, and wire
type lookups are fail-closed against the serialization policy (no type-name
fallback for an unknown CRC signature).

## Protocol facts that matter

### Request

```text
POST <moduleBase><relativePath>
Content-Type: text/x-gwt-rpc; charset=UTF-8
X-GWT-Permutation: <permutation hash from the .cache.js filename>
X-GWT-Module-Base: <moduleBase>
```

The permutation header is mandatory on GWT 2.11+; without it the stock servlet
throws `SecurityException: Blocked request without GWT permutation header`.

Body:

```text
7|0|<stringCount>|<moduleBase>|<strongName>|<service>|<method>|<paramType>...|
  <indexOfModuleBase>|<indexOfStrongName>|<indexOfService>|<indexOfMethod>|
  <paramCount>|<indexOfParamType>...|<parameter values>|
```

There is no `paramType` list before `paramCount`; the type names follow the
count. Parameter values are written after the type names, with `String` and
primitives using their value writers and everything else using the object
writer.

### Response

```text
//OK[<payload reversed>, [<string table>], <flags>, <version>]
//EX[<payload reversed>, [<string table>], <flags>, <version>]
```

The payload is written back-to-front so the JavaScript client can pop values.
Version 8 is JSON-like; version 7 is JavaScript-like (`NaN` and `Infinity` are
bare identifiers).

### Serialization policy

The GWT compiler emits `<serviceStrongName>.gwt.rpc` per RPC service. It is a
line-based file:

```text
@FinalFields, false
com.example.Dto, true, true, true, true, com.example.Dto/1234567, 1234567
com.example.Service, false, false, false, false, _, 7654321
```

The seventh column is the CRC32 type signature the server validates. A client
copies it verbatim; it does not need to recompute it. The policy does **not**
list field names or field types. Field layout comes from the DTO classes, which
is why build-time serializer generation is required on a non-reflective
runtime.

The policy strong name is the hash in the deployed `.cache.js` filename that
the proxy passes to its superclass:

```js
Cw.call(this, xe(), 'Replays', '196878C08D549E7E3070984AB75A9DFE', _C)
```

It is per service proxy. `StrongNameDiscovery.fromCompiledModule(js, "Replays")`
finds it by locating the `@RemoteServiceRelativePath` literal and taking the
nearest 32-hex token.

## Usage

### Discover a deployment at runtime

This path assumes a GWT-compiled module is loaded in the page. A pure TeaVM
client has no `.nocache.js`/`.cache.js` permutation; configure the values
explicitly instead (see below).

A browser can recover the three deployment values without a new server
endpoint:

- module base: the directory of the loaded `<module>.nocache.js`;
- permutation strong name: the 32-hex name of the loaded `<hash>.cache.js`
  (found through resource timing or a script tag);
- policy strong name and policy file: extracted from the cache JavaScript,
  then fetched from the module base.

```java
BrowserGwtRpcDiscovery.discover("myModule", "echo", new RpcCallback<>() {
  @Override public void onSuccess(GwtRpcDeployment deployment) {
    GwtRpcEndpoint endpoint = deployment.endpoint();
    EchoService_GwtRpcStub stub = new EchoService_GwtRpcStub(
        new GwtRpcAsyncClient(endpoint, new XhrRpcTransport()));
    stub.hello("Ada", callback);
  }

  @Override public void onFailure(Throwable failure) {
    // configuration problem or a missing artifact
  }
});
```

The protocol layer also accepts explicit values, which is the right choice for
a pure TeaVM client, a worker, a non-browser client, or a deployment that pins
the artifacts:

```java
GwtRpcDeployment deployment = new GwtRpcDeployment(
    moduleBaseUrl, permutationStrongNameOrTeavm, policyStrongName, policyText);
```

For a pure TeaVM client, pass `GwtRpcEndpoint.TEAVM_PERMUTATION` (or `null`,
which defaults to it). The stock GWT 2.11+ servlet only requires the header to
be present; a deployment with a stricter filter must use the real GWT
permutation hash.

### Configure an endpoint

```java
SerializationPolicy policy = SerializationPolicyLoader.parse(policyText);
SerializationRegistry registry = SerializationRegistry.standard(policy);
EchoService_GwtRpcSerializers.register(registry);

GwtRpcAsyncClient client = new GwtRpcAsyncClient(
    new GwtRpcEndpoint(moduleBaseUrl, serviceStrongName, permutationHash,
        policy, registry),
    new XhrRpcTransport());
```

### Pick a transport

`gwt-rpc-client` is a OneJar library. One JAR holds both transports, each in a
package marked for its platform:

| Platform | Transport | Discovery fetcher |
| --- | --- | --- |
| Browser, compiled by TeaVM | `io.instanto.gwtrpc.browser.XhrRpcTransport` | `XhrTextFetcher`, or `BrowserGwtRpcDiscovery` from the running page |
| JVM | `io.instanto.gwtrpc.jre.HttpClientRpcTransport` | `HttpClientTextFetcher` |

The application chooses one in its platform code. Nothing picks one for it,
because portable code cannot tell which platform it is on. TeaVM builds that
inherit `instanto-teavm-pom` read the JAR's target-platform index through
`instanto-teavm-onejar`, so the JVM transport never reaches the TeaVM
compiler. `elemental2-compat` is a `provided` dependency: TeaVM builds already
have it, and JVM users do not need it.

The JVM transport asks for gzip and decodes it, as a browser does. Without an
`Accept-Encoding` header, HTTP lets the server pick any coding, and Cloudflare
(and Miniflare) then gzip answers above about 130 bytes. A non-2xx answer is an
`RpcTransportException` whose message starts with the status and URL, followed
by the start of the body. `HttpClientRpcTransport` is both an
`AsyncRpcTransport`, whose callback runs on the `HttpClient` executor, and a
blocking `RpcTransport`.

```java
GwtRpcAsyncClient client = new GwtRpcAsyncClient(endpoint, new HttpClientRpcTransport());
```

### Encode and decode

The generated code is a thin layer over these primitives:

```java
SerializationStreamWriter request = client.newRequest();
request.beginCall("com.example.EchoService", "hello", "java.lang.String");
request.writeString("Ada");

client.invoke("echo", request, new RpcCallback<>() {
  @Override public void onSuccess(SerializationStreamReader response) {
    String result = response.readString();
  }

  @Override public void onFailure(Throwable failure) {
    // RpcRemoteException carries the decoded declared exception, when known.
  }
});
```

A `GwtRpcClient` with `RpcTransport` is the synchronous equivalent for JVM
tests and workers.

### Use from a GWT codebase compiled by TeaVM

If the codebase already has the standard `<Service>Async` interface, the
processor generates `<Service>_AsyncAdapter`. Existing call sites keep their
shape:

```java
EchoServiceAsync service = new EchoService_AsyncAdapter(client);
service.hello("Ada", new AsyncCallback<String>() {
  @Override public void onSuccess(String result) { }
  @Override public void onFailure(Throwable caught) { }
});
```

No Verrai and no sarto-invoke dependency is involved.

### Generate DTO serializers

Put `gwt-rpc-codegen` on the annotation-processor path. It reacts to the
existing GWT annotation, so the service interface does not change:

```xml
<annotationProcessorPaths>
  <path>
    <groupId>io.instanto</groupId>
    <artifactId>gwt-rpc-codegen</artifactId>
    <version>0.1.0-SNAPSHOT</version>
  </path>
</annotationProcessorPaths>
```

For `EchoService` it emits:

- `EchoResult_GwtRpcSerializer`, which reads and writes fields in GWT's order;
- `EchoKind` registration through `EnumSerializer`;
- object-array serializers for DTO, enum, boxed and nested reference arrays;
- `ThrowableSerializer` registrations for declared standard exceptions;
- `EchoService_GwtRpcSerializers.register(registry)` to install everything;
- `EchoService_GwtRpcStub`, a callback-based typed stub;
- `EchoService_AsyncAdapter` when `EchoServiceAsync` exists, so existing GWT
  `AsyncCallback` call sites keep working:

```java
EchoServiceAsync service = new EchoService_AsyncAdapter(client);
service.hello("Ada", callback);
```

Fields must be public or package-private, or have a public getter and setter.
Final, `transient` and `@GwtTransient` fields are skipped, matching GWT.

## Test fixtures

```sh
mvn test
```

`mvn test` also compiles the XHR transport with TeaVM and runs it in Chrome
(`XhrRpcTransportTeaVmTest`), and tests the JVM transport against a local
HTTP server, with and without gzip.

`gwt-rpc-fixture` starts one Jetty 12 server with two contexts: `/stock`
(ee8, the real GWT 2.13.1 `RemoteServiceServlet`) and `/generated` (ee11,
Servlet 6.1, this repository's `GwtRpcServlet`). The same client tests run
against both (`StockServletIntegrationTest`, `GeneratedServletIntegrationTest`)
and exercise:

- `String`, `String[]`, `int`, DTO, list, map and enum returns;
- every primitive parameter type, `long`, NaN and infinities, `void`;
- generated DTO serializers with arrays, enums, `Date` and nested DTOs;
- `//EX` decoding of a declared `IllegalArgumentException`, and the 500 for an
  undeclared exception;
- strings that need escaping;
- a real deployed GWT 2.8 policy, against both servers.

`ServerParityTest` sends identical raw requests to both servers and compares
status, content type, encoding and body byte for byte, including the error
paths. `GeneratedSignatureTest` checks the generated CRC signatures against
GWT's own `SerializabilityUtil`.

On JDK 17+, the stock servlet needs
`--add-opens java.base/java.lang=ALL-UNNAMED` because GWT's server reads
`Throwable.detailMessage` reflectively. The fixture's Surefire configuration
sets it; the generated server does not need it.

## Framework integration

The code generator emits only standard GWT-RPC stubs and serializers. It has no
Sarto, Verrai or `InvocationCapture` option. An application that wants to use the
generated stub through `Caller` can wrap it at the call site; that adapter lives
with the framework, not here.

## GWT-RPC or RequestFactory?

They are different server protocols. If the servlet container exposes only
RequestFactory (`RequestFactoryServlet` and `gwtRequest`), this GWT-RPC client
cannot call it, and the reverse is also true. Choose by what the deployed
server actually accepts.

The RequestFactory probe and a concrete implementation plan are in
[REQUESTFACTORY.md](REQUESTFACTORY.md).

## RequestFactory

RequestFactory is a different protocol: JSON-like payloads, `RequestFactory`
proxy codegen, `AutoBean`, and server-side `ServiceLayer` deobfuscation. It
does not use `.gwt.rpc` policies or the GWT-RPC stream layout.

The full RequestFactory client stack lives in the `gwt-requestfactory-*`
modules; see [REQUESTFACTORY.md](REQUESTFACTORY.md) for the wire format,
operation-key rules, editor bridge and entity proxy support.


## References

- GWT 2.13.1 `SerializationStreamWriter`, `SerializationStreamReader`,
  `SerializationPolicyLoader`, `RemoteServiceServlet`, `SerializabilityUtil`.
- Real RSTWeb compiled permutation and policy captured from
  `RSTWorkspace/RSTWeb/war/rstweb`.
