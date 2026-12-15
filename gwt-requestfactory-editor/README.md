# RequestFactory Editor bridge

This module provides the GWT Editor / `RequestFactoryEditorDriver` support for
the TeaVM RequestFactory stack. The data layer is already complete; this is the
UI-boundary project.

## API

`gwt-requestfactory-editor` supplies:

- `com.google.gwt.editor.client.EditorDriver`
- `EditorVisitor`
- `EditorContext`
- `ValueAwareEditor`
- `CompositeEditor`
- `SimpleBeanEditorDriver`
- `com.google.web.bindery.requestfactory.gwt.client.RequestFactoryEditorDriver`
- `com.google.gwt.editor.client.adapters.ListEditor`
- `com.google.gwt.editor.client.adapters.EditorSource`
- `com.google.gwt.editor.client.adapters.OptionalFieldEditor`
- `io.instanto.requestfactory.editor.RfEditorDelegate`
- `io.instanto.requestfactory.editor.RfEditorError`

These sit beside the editor classes supplied by `gwt-user-compat`
(`Editor`, `EditorDelegate`, `LeafValueEditor`, `IsEditor`, `EditorError`, …).

## Generator status

`gwt-requestfactory-editor-codegen` generates drivers for interfaces extending
`RequestFactoryEditorDriver<P, E>` and supports:

- flat and nested editors;
- `LeafValueEditor` / `HasValue` fields;
- `@Editor.Path` and `@Editor.Ignore`;
- `ListEditor` / `EditorSource` list traversal with element bindings;
- `IsEditor<E>` wrappers, including `OptionalFieldEditor`-based optional
  fields;
- custom `CompositeEditor` fields with generated `EditorChain`s and dynamic
  sub-editors;
- `ValueAwareEditor` fields such as list widgets (`setValue` / `flush`);
- `display`, `edit`, `flush`, `getPaths`, `initialize`;
- dirty-state comparison against the editable proxy;
- `ConstraintViolation` / deprecated `Violation` → `EditorError`;
- `EditorDelegate` propagation to the root, nested editors, list sub-editors,
  composite sub-editors and value-aware editors (`recordError`, `setDirty`);
- `GWT.create` service file generation;
- `EditorVisitor` traversal via generated `accept(...)` and
  `RfEditorContext` (paths, editors, model values, `setInModel`,
  synthetic composite traversal);
- `EditorDelegate.subscribe()` registration support in `RfEditorDelegate`;
- JVM and TeaVM/Chrome tests for display, edit, flush, paths, errors, lists,
  optional fields, composites, value-aware editors, delegates and traversal.

## Fixtures

- `gwt-requestfactory-editor-fixture`: a flat/nested `PersonEditor` fixture.
- `…fixture.dynatable`: a dynatablerf-shaped `DynaPersonEditor` using the real
  `com.google.gwt.sample.dynatablerf.shared` proxies, with a nested
  `DynaAddressEditor`, `IsEditor` + `OptionalFieldEditor` mentor selector, and a
  `ValueAwareEditor` time-slot list.
- `DynaPersonEditorWorkflowTest` mirrors the `PersonEditorWorkflow` flow:
  `initialize` → `display` → `edit` → mutate → `flush` → `getPaths`, including
  clearing the optional mentor.
- `DynaPersonEditorTeaVmTest` runs the same shape under TeaVM/Chrome.
- `EditorTraversalTest` covers `accept(...)` paths, `getFromModel` /
  `setInModel`, synthetic composite traversal and delegate subscription.

## Acceptance target

The GWT `dynatablerf` client's `PersonEditorWorkflow` is the acceptance target.
Its editor shape is now covered: nested `PersonEditor` / `AddressEditor`,
`ScheduleEditor` with a `TimeSlotListWidget`-style value-aware list, and the
`MentorSelector` optional field. Only GWT widget constructs (UiBinder, DialogBox,
CellTable) are outside this stack; the driver-facing parts are exercised.

`gwt-requestfactory-dynatable-demo` also runs the same shape in Chrome against a
stock `RequestFactoryServlet`.

## Notes

- Traversal visits the static editor hierarchy plus composite/list nodes;
  dynamic composite children are visited through
  `EditorContext.traverseSyntheticCompositeEditor`.
- `RfEditorDelegate.subscribe()` returns a removable registration; change
  propagation is left to delegates that choose to call editors directly.
