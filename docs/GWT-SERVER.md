# Reflection-free GWT-RPC and RequestFactory servers (plan)

> Status: plan. Nothing in this document is implemented yet.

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
2. **GWT-RPC server, developed on the JVM.** Needs only the Servlet API
   interfaces, so it is built and tested on Jetty against the existing
   fixtures while step 1 proceeds.
3. **GWT-RPC server on the edge.** Once steps 1 and the `sarto-edge-cf-servlet`
   build are done: same JAR, deployed to `wrangler dev`.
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
