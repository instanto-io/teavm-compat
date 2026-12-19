# TeaVM compatibility libraries

This project provides TeaVM implementations of selected Java browser APIs from
Elemental2, JsInterop base and GWT. It also provides tools for GWT templates
and browser resources. The compatibility libraries keep familiar Java package
and class names, so code using supported APIs can be compiled by TeaVM without
rewriting its imports.

## Choose the library

| Artifact | Provides |
| --- | --- |
| `jsinterop-base-compat` | TeaVM implementations of `Js`, `JsPropertyMap`, and `JsArrayLike` |
| `elemental2-compat` | Generated TeaVM bindings for Elemental2 core, DOM, promises, SVG, storage, IndexedDB, WebGL and media APIs |
| `gwt-user-compat` | A TeaVM implementation of the supported legacy `com.google.gwt.*` and `com.google.web.bindery.*` client APIs |
| `gwt-modular-services-compat` | TeaVM implementations of the supported `org.gwtproject.safehtml`, `i18n`, and `editor` APIs |
| `gwt-autobean-compat` | Shared AutoBean `Splittable` and TeaVM-safe JSON tree used by RequestFactory |
| `gwt-rpc-core` | GWT-RPC v7 policy parsing, request/response codec and serializers |
| `gwt-rpc-codegen` | Annotation processor for non-reflective GWT-RPC `TypeSerializer`s and stubs |
| `gwt-rpc-client` | GWT-RPC transports in one JAR: XHR for the browser (TeaVM), `HttpClient` for the JVM |
| `gwt-requestfactory-compat` | Source-compatible RequestFactory client API |
| `gwt-requestfactory-client` | RequestFactory JSON envelope, operation keys and proxy support |
| `gwt-requestfactory-browser` | Browser transport for RequestFactory |
| `gwt-requestfactory-codegen` | Proxy/context/factory and operation-key generation |
| `gwt-requestfactory-editor` | GWT Editor bridge and `RequestFactoryEditorDriver` support |
| `gwt-requestfactory-editor-codegen` | Generated `RequestFactoryEditorDriver` implementations |
| `gwt-uibinder-processor` | A javac annotation processor for supported UiBinder templates, ClientBundle resources, SafeHtmlTemplates and default string constants |
| `gwt-resources-compat-maven-plugin` | Packages widget CSS, scripts, fonts and images, generates code to load them, and copies them into an application's website folder |
| `jsinterop-binding-generator` | A build tool that adapts supported JsInterop declarations and JSNI bodies to TeaVM JSO |

`elemental2-compat` brings in `jsinterop-base-compat` automatically, and
`gwt-user-compat` brings in
[`instanto-teavm-classlib`](https://github.com/instanto-io/instanto-teavm), which
adds class-library methods TeaVM lacks while compiling.

See [Elemental2 coverage](docs/ELEMENTAL2.md) for the generated bindings,
including DOM, SVG, storage, IndexedDB, WebGL and media APIs. The
[UiBinder processor guide](gwt-uibinder-processor/README.md) and
[resource plugin guide](gwt-resources-compat-maven-plugin/README.md) show the
two build tools in use.

## GWT protocol runtimes

GWT-RPC and RequestFactory are separate protocol stacks, not GWT modules:

- they are plain TeaVM-side JARs; there is no `.gwt.xml` and no GWT permutation;
- the server remains the stock GWT `RemoteServiceServlet` or
  `RequestFactoryServlet` from `gwt-servlet`;
- generated stubs, serializers and proxy implementations are produced by the
  annotation processors;
- framework adapters (for example a Sarto/Verrai `Caller` bridge) live outside
  this repository.

See [GWT-RPC](docs/GWT-RPC.md) and
[RequestFactory](docs/REQUESTFACTORY.md) for the wire details and module
guides. [Reflection-free servers](docs/GWT-SERVER.md) is the plan for generated
server halves that also run on Cloudflare Workers.

## Versions

The port artifacts track the upstream API they implement, with a fourth
component for the compatibility revision:

| Artifact | Upstream | Version |
| --- | --- | --- |
| `jsinterop-base-compat` | JsInterop base 1.2.0 | `1.2.0.1` |
| `elemental2-compat` | Elemental2 1.4.0 | `1.4.0.1` |
| `gwt-user-compat` | GWT 2.13.1 | `2.13.1.1` |
| `gwt-modular-services-compat` | GWT modular services 2.13.1 | `2.13.1.1` |

Development builds append `-SNAPSHOT`. The build tools and the
`teavm-compat-bom` use the compatibility release train (`0.1.x`). Import the BOM
to align the set; pin individual compat artifacts only when you need a
different upstream baseline.

## Library ports

[charba-tea](https://github.com/instanto-io/charba-tea) adapts Charba core and
provides a six-example chart showcase. [Tealeaf](https://github.com/instanto-io/tealeaf)
maintains the gwty-leaflet Java API with a Leaflet 1.9.4 map demo. Each has its own
build, coordinates, tested-coverage notes and resource-ownership guide.

## Use the compatibility JAR instead of the upstream JAR

A compatibility library and the upstream library it replaces define classes in
the same Java packages. Do not put both implementations on the TeaVM classpath.
Classpath order would decide which class TeaVM sees, producing fragile builds
and confusing linkage failures.

In particular:

- replace `com.google.elemental2:*` and `com.google.jsinterop:base` with
  `elemental2-compat` in a TeaVM module;
- replace `org.gwtproject:gwt-user` with `gwt-user-compat`; and
- exclude upstream SafeHtml, editor, or i18n implementations when using
  `gwt-modular-services-compat`.

`com.google.jsinterop:jsinterop-annotations` contains annotations rather than
a competing run-time implementation and is safe to retain.

Modules that are compiled with GWT or J2CL should continue to use the upstream
libraries. These compatibility artifacts are the TeaVM side of that dependency
choice.

## What compatibility means

The primary goal is source compatibility: application and library source keeps
its existing imports while the build selects a TeaVM implementation.

Coverage is driven by real TeaVM consumers and is intentionally incremental. A
class or method not present in a compatibility JAR is currently unsupported.

The project includes browser contracts for the behavior it supports. Those
contracts compile with TeaVM and run in a browser, covering both API shape and
observable browser behavior.

See [GWT compatibility coverage and ownership](docs/GWT-COMPATIBILITY.md) for the
supported porting APIs, resource lifetimes, scheduling boundaries and limits.

## Use UiBinder with TeaVM

The UiBinder processor runs during Java compilation. Put it on the
annotation-processor path and include your `.ui.xml` templates and bundle
resources in the compiler inputs. It generates providers that the compatibility
runtime finds through `GWT.create`. The
[processor usage guide](gwt-uibinder-processor/README.md) and
[standalone application](examples/uibinder) show a complete example.

The [generation and linking design](docs/UIBINDER.md) explains how the
providers are discovered and linked into the browser application.

### Browser coverage and Sonar

The verification workflow uses TeaCoCo's original-bytecode JaCoCo mode for
`gwt-user-compat`. Its existing 67 browser contract tests run through TeaVMTestRunner;
the resulting probes are merged with matching JVM JaCoCo execution data before
reporting line and branch coverage. The original class denominator remains intact,
including methods that no browser test reaches. Production JARs are not instrumented.

Other modules retain Chromium source-map line coverage. The generic collector
omits `gwt-user-compat` when TeaCoCo owns its coverage, and a pre-Sonar check rejects
overlapping reports or changed original-bytecode denominators. Sonar's existing
quality gate is unchanged. See [the coverage guide](docs/BROWSER-COVERAGE.md) for
local commands, report ownership, failure handling and limitations.

## Quality

SpotBugs runs on every build. High-priority findings fail the build, and all findings are published to [code scanning](https://github.com/instanto-io/teavm-compat/security/code-scanning). SonarQube analysis runs on `main` against the organisation's private instance; maintainers see the gate, coverage and issue counts in the workflow summary. The Sonar quality gate is advisory, so a snapshot still publishes when only that gate fails.

See [Actions](https://github.com/instanto-io/teavm-compat/actions) for the latest verification and quality summary.

