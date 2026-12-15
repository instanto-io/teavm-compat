package com.google.gwt.editor.client.adapters;

import com.google.gwt.editor.client.CompositeEditor;
import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import java.util.Collections;
import java.util.List;

/** Manages a list of objects and their associated sub-editors. */
public class ListEditor<T, E extends Editor<? super T>> implements CompositeEditor<List<T>, T, E> {

  public static <T, E extends Editor<? super T>> ListEditor<T, E> of(EditorSource<E> source) {
    return new ListEditor<>(source);
  }

  private CompositeEditor.EditorChain<T, E> chain;
  private final EditorSource<E> editorSource;
  private ListEditorWrapper<T, E> list;

  protected ListEditor(EditorSource<E> source) {
    this.editorSource = source;
  }

  @Override
  public E createEditorForTraversal() {
    return editorSource.createEditorForTraversal();
  }

  @Override
  public void flush() {
    if (list != null) {
      list.flush();
    }
  }

  public List<E> getEditors() {
    return list == null ? Collections.emptyList() : list.getEditors();
  }

  public List<T> getList() {
    return list;
  }

  @Override
  public String getPathElement(E subEditor) {
    return "[" + list.getEditors().indexOf(subEditor) + "]";
  }

  @Override
  public void onPropertyChange(String... paths) {}

  @Override
  public void setDelegate(EditorDelegate<List<T>> delegate) {}

  @Override
  public void setEditorChain(CompositeEditor.EditorChain<T, E> chain) {
    this.chain = chain;
  }

  @Override
  public void setValue(List<T> value) {
    if (list == null && value == null) {
      return;
    }
    if (list != null && list.isSameValue(value)) {
      list.refresh();
      return;
    }
    if (list != null) {
      list.detach();
    }
    if (value == null) {
      list = null;
    } else {
      list = new ListEditorWrapper<>(value, chain, editorSource);
      list.attach();
    }
  }
}
