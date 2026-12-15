package com.google.gwt.editor.client;

/** Describes one editor in a hierarchy. */
public interface EditorContext<T> {

  String ROOT_PATH = "";

  CompositeEditor<T, ?, ?> asCompositeEditor();

  HasEditorDelegate<T> asHasEditorDelegate();

  HasEditorErrors<T> asHasEditorErrors();

  LeafValueEditor<T> asLeafValueEditor();

  ValueAwareEditor<T> asValueAwareEditor();

  boolean canSetInModel();

  T checkAssignment(Object value);

  String getAbsolutePath();

  Class<T> getEditedType();

  Editor<T> getEditor();

  EditorDelegate<T> getEditorDelegate();

  T getFromModel();

  void setInModel(T data);

  void traverseSyntheticCompositeEditor(EditorVisitor visitor);
}
