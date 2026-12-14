package com.google.gwt.editor.client;

/** An editor that receives values and reports its own changes. */
public interface ValueAwareEditor<T> extends HasEditorDelegate<T> {

  void flush();

  void onPropertyChange(String... paths);

  void setValue(T value);
}
