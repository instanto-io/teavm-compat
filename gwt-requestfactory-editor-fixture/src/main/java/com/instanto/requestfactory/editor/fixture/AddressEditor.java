package com.instanto.requestfactory.editor.fixture;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.HasEditorDelegate;

public final class AddressEditor implements Editor<AddressProxy>, HasEditorDelegate<AddressProxy> {
  public final StringEditor city = new StringEditor();
  public EditorDelegate<AddressProxy> delegate;

  @Override
  public void setDelegate(EditorDelegate<AddressProxy> delegate) {
    this.delegate = delegate;
  }
}
