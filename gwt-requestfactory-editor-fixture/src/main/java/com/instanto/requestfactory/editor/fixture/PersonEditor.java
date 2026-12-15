package com.instanto.requestfactory.editor.fixture;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.HasEditorDelegate;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.editor.client.adapters.EditorSource;
import com.google.gwt.editor.client.adapters.ListEditor;

public final class PersonEditor implements Editor<PersonProxy>, HasEditorDelegate<PersonProxy> {

  public EditorDelegate<PersonProxy> delegate;
  public final LeafValueEditor<String> name = new StringEditor();

  @Editor.Path("description")
  public final LeafValueEditor<String> summary = new StringEditor();

  public final AddressEditor address = new AddressEditor();

  public final ListEditor<TimeSlotProxy, TimeSlotEditor> timeSlots =
      ListEditor.of(
          new EditorSource<TimeSlotEditor>() {
            @Override
            public TimeSlotEditor create(int index) {
              return new TimeSlotEditor();
            }
          });

  @Override
  public void setDelegate(EditorDelegate<PersonProxy> delegate) {
    this.delegate = delegate;
  }
}
