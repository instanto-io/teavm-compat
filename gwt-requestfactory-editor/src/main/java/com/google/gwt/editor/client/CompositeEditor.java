package com.google.gwt.editor.client;

/** An editor that owns a dynamic collection of sub-editors. */
public interface CompositeEditor<T, C, E extends Editor<? super C>> extends ValueAwareEditor<T> {

  interface EditorChain<C, E extends Editor<? super C>> {
    void attach(C object, E subEditor);

    void detach(E subEditor);

    C getValue(E subEditor);
  }

  E createEditorForTraversal();

  String getPathElement(E subEditor);

  void setEditorChain(EditorChain<C, E> chain);
}
