package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.editor.client.ValueAwareEditor;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;

/**
 * A value-aware label editor for the optional mentor, mirroring the GWT dynatablerf {@code
 * NameLabel}.
 */
public final class MentorNameEditor implements ValueAwareEditor<PersonProxy> {

  public final LeafValueEditor<String> name;
  public EditorDelegate<PersonProxy> delegate;

  public MentorNameEditor(DomTextEditor nameEditor) {
    this.name = nameEditor;
  }

  @Override
  public void setValue(PersonProxy value) {
    name.setValue(value == null ? "" : value.getName());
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
