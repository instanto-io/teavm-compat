package io.instanto.requestfactory.editor;

import com.google.gwt.editor.client.CompositeEditor;
import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorContext;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.EditorVisitor;
import com.google.gwt.editor.client.HasEditorDelegate;
import com.google.gwt.editor.client.HasEditorErrors;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.editor.client.ValueAwareEditor;

/**
 * {@link EditorContext} implementation used by generated editor drivers when traversing their
 * hierarchy with an {@link EditorVisitor}.
 *
 * @param <T> the type of data edited by the current editor
 */
public final class RfEditorContext<T> implements EditorContext<T> {

  /** Sets a new value in the model being edited. */
  public interface Setter {
    void set(Object value);
  }

  private final String path;
  private final Editor<T> editor;
  private final T value;
  private final Setter setter;
  private final EditorDelegate<T> delegate;

  @SuppressWarnings("unchecked")
  public RfEditorContext(
      String path, Object editor, Object value, Setter setter, EditorDelegate<?> delegate) {
    this.path = path == null ? ROOT_PATH : path;
    this.editor = (Editor<T>) editor;
    this.value = (T) value;
    this.setter = setter;
    this.delegate = (EditorDelegate<T>) delegate;
  }

  @Override
  @SuppressWarnings("unchecked")
  public CompositeEditor<T, ?, ?> asCompositeEditor() {
    return editor instanceof CompositeEditor ? (CompositeEditor<T, ?, ?>) editor : null;
  }

  @Override
  @SuppressWarnings("unchecked")
  public HasEditorDelegate<T> asHasEditorDelegate() {
    return editor instanceof HasEditorDelegate ? (HasEditorDelegate<T>) editor : null;
  }

  @Override
  @SuppressWarnings("unchecked")
  public HasEditorErrors<T> asHasEditorErrors() {
    return editor instanceof HasEditorErrors ? (HasEditorErrors<T>) editor : null;
  }

  @Override
  @SuppressWarnings("unchecked")
  public LeafValueEditor<T> asLeafValueEditor() {
    return editor instanceof LeafValueEditor ? (LeafValueEditor<T>) editor : null;
  }

  @Override
  @SuppressWarnings("unchecked")
  public ValueAwareEditor<T> asValueAwareEditor() {
    return editor instanceof ValueAwareEditor ? (ValueAwareEditor<T>) editor : null;
  }

  @Override
  public boolean canSetInModel() {
    return setter != null;
  }

  @Override
  @SuppressWarnings("unchecked")
  public T checkAssignment(Object candidate) {
    return (T) candidate;
  }

  @Override
  public String getAbsolutePath() {
    return path;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Class<T> getEditedType() {
    return (Class<T>) (value == null ? Object.class : value.getClass());
  }

  @Override
  public Editor<T> getEditor() {
    return editor;
  }

  @Override
  public EditorDelegate<T> getEditorDelegate() {
    return delegate;
  }

  @Override
  public T getFromModel() {
    return value;
  }

  @Override
  public void setInModel(T data) {
    if (setter == null) {
      throw new IllegalStateException("Editor is read-only: " + path);
    }
    setter.set(data);
  }

  @Override
  @SuppressWarnings({"rawtypes", "unchecked"})
  public void traverseSyntheticCompositeEditor(EditorVisitor visitor) {
    CompositeEditor composite = asCompositeEditor();
    if (composite == null) {
      throw new IllegalStateException("Not a CompositeEditor: " + path);
    }
    Object child = composite.createEditorForTraversal();
    if (child == null) {
      return;
    }
    String element = composite.getPathElement((Editor) child);
    RfEditorContext<Object> context =
        new RfEditorContext<>(path + (element == null ? "" : element), child, null, null, null);
    if (visitor.visit(context)) {
      visitor.endVisit(context);
    }
  }
}
