package com.google.gwt.editor.client.adapters;

import com.google.gwt.editor.client.CompositeEditor;
import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.LeafValueEditor;

/**
 * Edits an optional field that may be null or reassigned while editing. Typical consumers expose it
 * through {@link com.google.gwt.editor.client.IsEditor}.
 *
 * @param <T> the type of data being managed
 * @param <E> the type of sub-editor
 */
public class OptionalFieldEditor<T, E extends Editor<? super T>>
    implements CompositeEditor<T, T, E>, LeafValueEditor<T> {

  public static <T, E extends Editor<? super T>> OptionalFieldEditor<T, E> of(E subEditor) {
    return new OptionalFieldEditor<>(subEditor);
  }

  private CompositeEditor.EditorChain<T, E> chain;
  private T currentValue;
  private final E subEditor;

  protected OptionalFieldEditor(E subEditor) {
    this.subEditor = subEditor;
  }

  @Override
  public E createEditorForTraversal() {
    return subEditor;
  }

  @Override
  public void flush() {
    currentValue = chain.getValue(subEditor);
  }

  @Override
  public String getPathElement(E subEditor) {
    return "";
  }

  @Override
  public T getValue() {
    return currentValue;
  }

  @Override
  public void onPropertyChange(String... paths) {}

  @Override
  public void setDelegate(EditorDelegate<T> delegate) {}

  @Override
  public void setEditorChain(CompositeEditor.EditorChain<T, E> chain) {
    this.chain = chain;
  }

  @Override
  public void setValue(T value) {
    if (currentValue != null && value == null) {
      chain.detach(subEditor);
    }
    currentValue = value;
    if (value != null) {
      chain.attach(value, subEditor);
    }
  }
}
