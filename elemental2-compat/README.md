# Browser APIs for TeaVM

## Why this group exists

Elemental2 and JsInterop base are how modern GWT and J2CL code reaches the
browser. Their JARs contain declarations for the GWT and J2CL compilers, with no
code behind them that TeaVM can run. TeaVM has its own way to describe
JavaScript, JSO. This group translates one into the other.

The translation is generated from the upstream JARs, not written by hand. That
keeps it complete, and moving to a new Elemental2 release is a version change
rather than a port. It is kept apart from the GWT APIs because plenty of code
uses Elemental2 and no GWT widget at all.

| Module | Why it is separate |
| --- | --- |
| `jsinterop-base-compat` | `Js`, `JsPropertyMap` and `JsArrayLike`. Written by hand: these are behaviour, not declarations |
| `elemental2-compat` | All nine Elemental2 modules, generated during the build |
| `jsinterop-binding-generator` | The generator. A build tool that other JsInterop libraries can use for their own bindings |

`elemental2-compat` has no Java source of its own; see
[Elemental2 coverage](../docs/ELEMENTAL2.md) for how it is generated and checked.
