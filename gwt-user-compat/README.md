# TeaVM GWT Compatibility

An implementation of selected `com.google.gwt.*` APIs against TeaVM's browser APIs.

Applications normally receive it through a TeaVM widget library, but may use it
directly when porting their own GWT code.

## Why this group exists

This is the main module of teavm-compat's GWT group. GWT's client library cannot
simply be recompiled: it calls into the GWT compiler through `GWT.create`, JSNI
and generated classes. This group reimplements the parts applications use, and
does at Java compile time what GWT's generators did.

| Module | Why it is separate |
| --- | --- |
| `gwt-user-compat` | The runtime API: widgets, DOM, events and scheduling |
| [`gwt-uibinder-processor`](../gwt-uibinder-processor/README.md) | Replaces GWT's generators for UiBinder and bundles. A compile-time tool |
| [`gwt-resources-compat-maven-plugin`](../gwt-resources-compat-maven-plugin/README.md) | Packages widget scripts, styles and images. A Maven build step |
| `gwt-modular-services-compat` | The same services under their newer `org.gwtproject` names, for libraries that no longer use `gwt-user` |
| [`gwt-api`](../gwt-api/README.md), `gwt-user-compat-tests` | Contracts that run against GWT and against this implementation |

Browser access comes from the [browser group](../elemental2-compat/README.md).
GWT-RPC and RequestFactory are protocols, not client APIs, and live in
[gwt-remoting](https://github.com/instanto-io/gwt-remoting).

## What it is for

GWT widget code is written against `RootPanel`, `Widget`, `Element`, `HandlerManager`
and so on. Those classes are part of the GWT compiler's own library, so they are not
available when TeaVM compiles the same source. This module supplies them.

The compatibility classes let code written for the GWT API compile and run under
TeaVM, subject to the tested surface described below.

## What it covers

The implemented surface includes:

- `com.google.gwt.user.client.ui` — the widget and panel hierarchy, `RootPanel`,
  `Composite`, `UIObject`
- `com.google.gwt.dom.client` — `Document`, `Element` and the typed elements
- `com.google.gwt.event` — the handler and event machinery
- `com.google.gwt.core.client` — `GWT`, `Scheduler`, `ScriptInjector`,
  `JavaScriptObject`
- `com.google.gwt.safehtml`, `com.google.gwt.i18n`, parts of `cellview`

`GWT.create` is the interesting one. GWT resolves it by deferred binding at compile
time; here it resolves through `ServiceLoader`, and a generated service file registers
the implementation. That is how UiBinder templates work on this backend without a GWT
generator.

## Where it differs from GWT

Deliberately, in places, and those differences are the reason the contract tests
exist. Two worth knowing if you read the source:

- `UIObject.getElement()` returns `com.google.gwt.dom.client.Element`. GWT returns the
  deprecated `com.google.gwt.user.client.Element`.
- `Node.appendChild` is not generic here.

Neither matters for code compiled from source against this layer, which is how the
widgets are built. They matter only for bytecode compiled against `gwt-user` and then
linked against this — which is exactly what the contract tests are.

## Keeping it honest

[`gwt-user-compat-tests`](../gwt-user-compat-tests) runs a shared set of
assertions about GWT behaviour against this implementation. The same assertions run
against the real `gwt-user` in
[`gwt-bootstrap-widget-tests`](https://github.com/instanto-io/bootstrap-widgets/tree/main/gwt/gwt-bootstrap-widget-tests) and
[`gwt-user-jvm-contract-tests`](https://github.com/instanto-io/bootstrap-widgets/tree/main/gwt/gwt-user-jvm-contract-tests). A contract
that passes on one and fails on the other is a divergence, and it is reported as one.

Adding a contract is how you record a piece of GWT behaviour the widgets have come to
depend on. That is more useful than it sounds: several real defects in this layer were
found that way, including `Composite` never telling the widget it wraps that it had
been attached, so nothing below one ever started.

## Canvas and native arrays

`Canvas.createIfSupported()` creates an HTML canvas when the browser supports a
2D context. The current API covers coordinate dimensions, `Context2d.scale`, drawing
a video frame with `drawImage`, and PNG or explicitly typed data-URL export.
It is a limited canvas API, not the full GWT drawing surface. `CanvasElement.as`
keeps the underlying DOM element when obtaining a typed wrapper.

`JsArrayString.createArray()` returns a string-array wrapper, including when called
as `JsArrayString.createArray().cast()`. Its values remain in a native JavaScript
array. Browser tests cover creation, mutation and reading through that wrapper.
`jsinterop.base.Js.asAny(Object[])` also converts Java argument arrays to native
JavaScript arrays, including wrapped DOM values and primitive elements. This lets
native widget methods receive the argument shape expected by browser plugins.
`JavaScriptObject.toString()` uses the wrapped browser value's string form, including
for numeric results.
