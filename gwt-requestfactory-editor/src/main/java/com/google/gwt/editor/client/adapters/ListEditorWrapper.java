package com.google.gwt.editor.client.adapters;

import com.google.gwt.editor.client.CompositeEditor;
import com.google.gwt.editor.client.Editor;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;

/** Synchronizes a list of objects and its sub-editors. */
final class ListEditorWrapper<T, E extends Editor<? super T>> extends AbstractList<T> {

  private final List<T> backing;
  private final CompositeEditor.EditorChain<T, E> chain;
  private final List<E> editors;
  private final EditorSource<E> editorSource;
  private final List<T> workingCopy;

  ListEditorWrapper(
      List<T> backing, CompositeEditor.EditorChain<T, E> chain, EditorSource<E> editorSource) {
    this.backing = backing;
    this.chain = chain;
    this.editorSource = editorSource;
    this.editors = new ArrayList<>(backing.size());
    this.workingCopy = new ArrayList<>(backing);
  }

  @Override
  public void add(int index, T element) {
    workingCopy.add(index, element);
    E subEditor = editorSource.create(index);
    editors.add(index, subEditor);
    for (int i = index + 1, j = editors.size(); i < j; i++) {
      editorSource.setIndex(editors.get(i), i);
    }
    chain.attach(element, subEditor);
  }

  @Override
  public T get(int index) {
    return workingCopy.get(index);
  }

  @Override
  public T remove(int index) {
    T value = workingCopy.remove(index);
    E subEditor = editors.remove(index);
    editorSource.dispose(subEditor);
    for (int i = index, j = editors.size(); i < j; i++) {
      editorSource.setIndex(editors.get(i), i);
    }
    chain.detach(subEditor);
    return value;
  }

  @Override
  public T set(int index, T element) {
    T previous = workingCopy.set(index, element);
    chain.attach(element, editors.get(index));
    return previous;
  }

  @Override
  public int size() {
    return workingCopy.size();
  }

  void attach() {
    editors.addAll(editorSource.create(workingCopy.size(), 0));
    for (int i = 0, j = workingCopy.size(); i < j; i++) {
      chain.attach(workingCopy.get(i), editors.get(i));
    }
  }

  void detach() {
    for (E editor : editors) {
      chain.detach(editor);
      editorSource.dispose(editor);
    }
  }

  void flush() {
    for (int i = 0, j = workingCopy.size(); i < j; i++) {
      E subEditor = editors.get(i);
      T value = chain.getValue(subEditor);
      if (workingCopy.get(i) != value) {
        workingCopy.set(i, value);
      }
    }
    backing.clear();
    backing.addAll(workingCopy);
  }

  List<E> getEditors() {
    return editors;
  }

  boolean isSameValue(List<T> value) {
    return backing == value;
  }

  void refresh() {
    int i = 0;
    for (T item : backing) {
      if (i < size()) {
        set(i, item);
      } else {
        add(i, item);
      }
      i++;
    }
    while (backing.size() < size()) {
      remove(size() - 1);
    }
  }
}
