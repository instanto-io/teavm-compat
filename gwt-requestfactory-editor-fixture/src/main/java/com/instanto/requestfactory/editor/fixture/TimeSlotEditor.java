package com.instanto.requestfactory.editor.fixture;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.HasEditorDelegate;
import com.google.gwt.editor.client.LeafValueEditor;

public final class TimeSlotEditor
    implements Editor<TimeSlotProxy>, HasEditorDelegate<TimeSlotProxy> {
  public final LeafValueEditor<Integer> dayOfWeek = new IntEditor();
  public EditorDelegate<TimeSlotProxy> delegate;

  @Override
  public void setDelegate(EditorDelegate<TimeSlotProxy> delegate) {
    this.delegate = delegate;
  }
}
