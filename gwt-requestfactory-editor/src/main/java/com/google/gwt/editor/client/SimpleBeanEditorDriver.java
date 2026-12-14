package com.google.gwt.editor.client;

/** A small editor driver for plain Java beans. */
public interface SimpleBeanEditorDriver<T, E extends Editor<? super T>> extends EditorDriver<T> {

  void edit(T object);

  @Override
  T flush();

  void initialize(E editor);
}
