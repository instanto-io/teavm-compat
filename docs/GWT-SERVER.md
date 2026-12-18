# Reflection-free GWT-RPC and RequestFactory servers

> Status: step 2 (GWT-RPC server on the JVM) is implemented and tested; step 1
> (Servlet API under TeaVM) has been spiked, see below. Step 3 has been spiked
> and runs in workerd (Miniflare) in sarto-edge CI; step 4 is still a plan.

The client stacks in this repository ([GWT-RPC](GWT-RPC.md),
[RequestFactory](REQUESTFACTORY.md)) talk to the stock GWT servlets
(`RemoteServiceServlet`, `RequestFactoryServlet`). Those servlets resolve
methods, types and properties by reflection, so they run only on a JVM. This
plan adds generated server halves so the same services can also run where
reflection is unavailable, starting with Cloudflare Workers through
[`sarto-edge-cf-servlet`](https://github.com/instanto-io/sarto-edge/tree/servlet-adapter-sketch/sarto-edge-cf-servlet).

The rule is the one the clients already follow: what the stock server does by
reflection at run time, the annotation processors generate at build time.

## Goal: one servlet JAR, two hosts

Each server module is an ordinary `jakarta.servlet.http.HttpServlet` subclass
that calls generated code and nothing reflective. It therefore runs:

- on a JVM container (Tomcat, Jetty) as is, with no `--add-opens`; and
- on the edge, where `sarto-edge-cf-servlet` supplies the Servlet API over the
  Worker fetch handler and its processor registers the `@WebServlet`.

Both protocols are synchronous request/response, which suits the edge
adapter's model of reading the body before the servlet runs.

## Order of work

The edge needs a Servlet API that TeaVM can compile, but the server modules
do not wait for it:

1. **Servlet API under TeaVM (edge prerequisite).** Spike whether TeaVM
   compiles stock `jakarta.servlet-api` 6.1 as reached from
   `HttpServlet.service`. Known risks: `HttpServlet.doOptions` finds overridden
   `doXxx` methods by reflection, and several API classes load message
   `ResourceBundle`s. If it fails, add a `jakarta-servlet-compat` module here,
   in the same style as the other compat ports (upstream 6.1.0, compat
   `6.1.0.1`): TeaVM-safe copies of the few concrete classes (`GenericServlet`,
   `HttpServlet`, `Cookie`, the request/response wrappers) with the interfaces
   unchanged. It belongs in this repository because it is an API compatibility
   port, not Worker code.

   *Spike result* (`sarto-edge`, `examples/servlet-spike-worker`): stock 6.1.0
   compiles once two paths are dealt with. The inherited `HttpServlet.doTrace`
   reaches `List.parallelStream` and `java.io.CharConversionException`, which
   the TeaVM classlib lacks; the spike servlet overrides `doTrace`. Message
   bundles load once a `META-INF/services/java.util.ResourceBundle` entry is
   present. `doOptions` compiles but answers `Allow: TRACE, OPTIONS` because
   `getDeclaredMethods` is empty without reflection metadata. These gaps are
   better closed in the TeaVM classlib (or a `ReflectionPolicy` for the
   servlet's `doXxx` methods) than by a `jakarta-servlet-compat` copy, so that
   module is not needed yet. Both gaps are now closed (instanto-teavm#6 and
   sarto-edge's `HttpServletReflectionPolicy`), and the servlet spike runs in
   workerd (Miniflare) in sarto-edge CI.
2. **GWT-RPC server, developed on the JVM.** Needs only the Servlet API
   interfaces, so it is built and tested on Jetty against the existing
   fixtures while step 1 proceeds. *Done*: see "GWT-RPC server: as built".
3. **GWT-RPC server on the edge.** Once steps 1 and the `sarto-edge-cf-servlet`
   build are done: same JAR, deployed to `wrangler dev`. *Spiked*: see
   "GWT-RPC server: edge spike".
4. **RequestFactory server**, same pattern: JVM first, then edge.

Steps 2 and 4 are what prove the "one JAR, two hosts" layout; step 1 is what
makes the second host possible.

## GWT-RPC server

`TypeSerializer` already works both ways (`instantiate`, `deserialize`,
`serialize`), so the generated DTO serializers are reused unchanged. New work:

| Piece | Module | Notes |
| --- | --- | --- |
| Request reader | `gwt-rpc-core` | Reads the pipe-delimited v7 request (string table, then module base, strong name, service, method, parameter types, values). Generalise `SerializationStreamReader` over a payload interface so it reads both the response and the request format. |
| Response writer | `gwt-rpc-core` | Writes `//OK[...]` / `//EX[...]`, payload reversed, string table, flags, version. Mirror of `ResponsePayload`. |
| Dispatcher | `gwt-rpc-codegen` | One generated `<Service>_Dispatcher` per `@RemoteService`: method name plus parameter type signature, then a direct call on the implementation, then serialise the result or a declared exception. Overloads are told apart by the type signature, as in the stock server. |
| Servlet | new `gwt-rpc-server` | `HttpServlet` that checks `X-GWT-Permutation`, reads the body, finds the dispatcher, and writes the response. Implementations are registered without reflection: a generated registry or CDI injection, never `Class.forName`. |
| Type policy | `gwt-rpc-server` | Every type read from a request must be allowed. With generated clients, the generated serializer registry is the whitelist. For GWT-compiled clients, check the `.gwt.rpc` policy for the request's strong name with `SerializationPolicyLoader`; on the edge the policy files ship as Worker assets. CRC signatures are validated as the stock server does. |

Tests: run the existing `gwt-rpc-fixture` client tests against the generated
server as well as the stock one, so the stock servlet acts as the reference
for every case, including the real deployed GWT 2.8 policy.

### GWT-RPC server: as built

| Piece | Where |
| --- | --- |
| Request parsing | `gwt-rpc-core` `stream.RequestPayload`; `SerializationStreamReader` reads any `StreamPayload` (request or response). Unknown version or flags raise `IncompatibleStreamException`. |
| Response writing | `SerializationStreamWriter.forResponse(...)`: reversed payload, quoted `long`s, bare `NaN`/`Infinity`, `].concat([` array splitting and GWT's exact string escaping. |
| Protocol core | `gwt-rpc-core` `server.GwtRpcServer.process(body, strongName)`: host-neutral, no Servlet API. Strong-name check, policy lookup, interface and method resolution, parameter reads through a `ReadGuard` (CRC check, `instantiableOnServer`), `//OK`/`//EX`, and the out-of-date `IncompatibleRemoteServiceException`. |
| Dispatcher | `gwt-rpc-codegen` generates `<Service>_GwtRpcDispatcher implements RpcDispatcher`: a `switch` on `name(paramTypes)`, a direct call, and an `RpcOutcome` that marks whether a thrown exception was declared. |
| Signatures | Generated serializers carry their CRC32 serialization signature, computed at build time as `SerializabilityUtil` does it. JDK types without a generated serializer use the policy file's signature. |
| Servlet | `gwt-rpc-server` `servlet.GwtRpcServlet` (jakarta 6.1): content-type and charset checks, `X-GWT-Permutation`, gzip over 256 bytes, `Content-Disposition: attachment`, 500 with GWT's generic message. Policies come from a `SerializationPolicyProvider`; the default reads `<module>/<strongName>.gwt.rpc` from the `ServletContext`. |

Behaviour follows GWT 2.13.1's `RemoteServiceServlet` and `RPC` classes; the
parity test in `gwt-rpc-fixture` is the reference. The only differences it
allows are the container's charset parameter on non-200 responses, and the
wording of two `IncompatibleRemoteServiceException` messages (a wrong
parameter type and an unknown interface), where the generated server cannot
name a Java class it never loaded.

Not yet covered:

- elided type names (`FLAG_ELIDE_TYPE_NAMES`) and RPC tokens are implemented
  but untested, since the fixture clients send neither;
- an XSRF token is read but not validated;
- policies with `@FinalFields, true` use the policy's signatures rather than
  generated ones;
- a request whose strong name has no policy gets an
  `IncompatibleRemoteServiceException`; there is no fallback to a legacy
  policy.

### GWT-RPC server: edge spike

sarto-edge `examples/gwt-rpc-spike-worker` serves the fixture's `EchoService`
with `GwtRpcServlet` and its generated dispatcher, compiled with TeaVM 0.17 and
run through `sarto-edge-cf-servlet`. `ServerParityTest` can write what it sends
to GWT's stock servlet and what that servlet answers
(`-Dgwtrpc.recordStock=<dir>`, see `StockRecording`). `GwtRpcSpikeWorkerIT`
replays those 41 requests against the staged worker in Miniflare, so in
workerd, in sarto-edge CI (a Node script does the same without Docker): 40
answers match the stock servlet, gzip included. The one difference is in the service:
`EchoService.mix` adds a `float`, which Java rounds to float precision and
TeaVM's JavaScript backend does not (GWT-compiled JavaScript does not either).

What the spike changed:

- **Checked reads.** TeaVM's JavaScript output does not check casts, so the
  generated `(List) reader.readObject()` let a `String` reach
  `EchoService.reverse`. Generated code now calls
  `reader.readObject(List.class, "java.util.List<java.lang.String>")`, which
  checks with `Class.isInstance` and fails with GWT's message. This covers
  parameters, fields and return values, on the JVM as well.
- **Policies** are read unchanged through `ServletContext.getResourceAsStream`.
  The Worker adapter serves that from `META-INF/resources/` and builds in the
  files a JAR lists in `META-INF/sarto-edge/servlet-resources`, because TeaVM
  embeds resources only by name.
- **Adapter fixes:** a body the servlet encoded itself (gzip) is passed with
  `encodeBody: "manual"`, so workerd does not compress it again, and the
  content type is written as Tomcat and Jetty write it
  (`application/json;charset=utf-8`).

In workerd, the servlet's own gzip answer arrives compressed once, as the stock
servlet sends it. workerd also gzips small answers that GWT leaves plain when the
client accepts gzip, as Cloudflare does in production; clients decode that
transparently, so the test compares content encoding as transport and bodies
decoded.

Since then the example has become an application rather than a spike:

- **Registration.** The servlets are `@WebServlet` subclasses of
  `GwtRpcServlet`, registered by sarto-edge's servlet processor and CDI.
- **Policies as static assets.** The `/app` policy is no longer built into the
  Worker. It sits in the GWT war directory, served as the Worker's static
  assets, and `ServletContext.getResourceAsStream` reads it through the
  `ASSETS` binding (sarto-edge `WorkerResources`), waiting for the fetch with
  TeaVM's async support. Policies of any size therefore stay out of the Worker
  script; KV or R2 work the same way. `ServletContextPolicyProvider` caches a
  found or missing policy, but not a read that failed, so a binding that was
  briefly unreachable is asked again on the next request.
- **A real client.** sarto-edge `GwtRpcClientWorkerIT` drives this fixture's
  generated client (`EchoService_GwtRpcStub`) against the Worker in Miniflare:
  the 17 calls of `GwtRpcIntegrationTest`, and 20 concurrent first calls that
  each wait for the policy. Clients must accept gzip, as browsers do: a request
  without `Accept-Encoding` accepts any coding, so Miniflare (like Cloudflare)
  compresses larger answers.

Not yet checked: deploying to Cloudflare itself, and a GWT-compiled client in a
browser.

## RequestFactory server

Larger, but the hard parts are generated from information the client
processor already has. The envelope, JSON tree (`gwt-autobean-compat`) and
operation keys are shared with the client; the processor already emits a
`DeobfuscatorBuilder`, which is a server-side artefact in stock GWT.

| Piece | Notes |
| --- | --- |
| AutoBeans | No `java.lang.reflect.Proxy`: generate an implementation per `EntityProxy`/`ValueProxy` interface, as the client side does. |
| Service layer | Generated replacement for `ServiceLayer`: operation key to a direct call on the domain service or instance method, including the synthetic `find` (`"?"`). |
| Property copying | Generated per `@ProxyFor`/`@ProxyForName` pair: proxy properties to domain getters/setters and back, including nested proxies, collections, maps and enums. |
| Locators | `Locator`/`ServiceLocator` are application code, instantiated through a generated registry or CDI. On the edge they can sit on `sarto-edge-cf-persistence-d1` or key/value storage. |
| Entity changes | Stable ids, versions and `EntityProxyChange` (persist/update/delete) computed as the stock `SimpleRequestProcessor` does. |
| Violations | Optional JSR-303. Report through the existing violation envelope; validation itself needs generated validators or is left to the domain code. |
| Servlet | new `gwt-requestfactory-server`: `HttpServlet` at `gwtRequest`, using the generated factory-specific service layer. |

Tests: the RequestFactory fixture and editor fixture suites, run against both
the stock `RequestFactoryServlet` and the generated server.

## Servlet API flavour

The fixtures use `javax.servlet` because stock `gwt-servlet` does. The new
server modules target `jakarta.servlet` (Servlet 6), which is what
`sarto-edge-cf-servlet` implements. A `javax` build can be produced later with
the Eclipse Transformer if a javax container needs it.

## Open questions

- Where implementations come from: a generated registry from an annotation on
  the implementation class, CDI (`@Inject` into the servlet), or both.
- Whether the processors should emit the `@WebServlet` themselves (with the
  path from `@RemoteServiceRelativePath`), so an application writes only the
  service interface and implementation.
- Streaming or very large requests are out of scope: both protocols send
  bounded bodies, and the edge adapter buffers them.
