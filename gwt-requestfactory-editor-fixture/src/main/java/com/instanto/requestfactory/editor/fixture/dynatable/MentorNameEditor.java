package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.editor.client.ValueAwareEditor;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.instanto.requestfactory.editor.fixture.StringEditor;

/** Mirrors the dynatablerf {@code NameLabel}: a value-aware label editor. */
public final class MentorNameEditor implements ValueAwareEditor<PersonProxy> {

  @Editor.Path("name")
  public final LeafValueEditor<String> name = new StringEditor();

  public EditorDelegate<PersonProxy> delegate;
  public int setValueCalls;

  @Override
  public void setValue(PersonProxy value) {
    setValueCalls++;
    name.setValue(value == null ? null : value.getName());
  }

  @Override
  public void flush() {}

  @Override
  public void onPropertyChange(String... paths) {}

  @Override
  public void setDelegate(EditorDelegate<PersonProxy> delegate) {
    this.delegate = delegate;
  }
}
