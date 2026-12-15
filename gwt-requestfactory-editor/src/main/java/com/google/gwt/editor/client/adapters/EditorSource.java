package com.google.gwt.editor.client.adapters;

import com.google.gwt.editor.client.Editor;
import java.util.ArrayList;
import java.util.List;

/** Creates and disposes sub-editors for list-like editors. */
public abstract class EditorSource<E extends Editor<?>> {

  public abstract E create(int index);

  public List<E> create(int count, int index) {
    List<E> editors = new ArrayList<>(count);
    for (int i = 0; i < count; i++) {
      editors.add(create(index + i));
    }
    return editors;
  }

  public E createEditorForTraversal() {
    E editor = create(0);
    dispose(editor);
    return editor;
  }

  public void dispose(E subEditor) {}

  public void setIndex(E editor, int index) {}
}
