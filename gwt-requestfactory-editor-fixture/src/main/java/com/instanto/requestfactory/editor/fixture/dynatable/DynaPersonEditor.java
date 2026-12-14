package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.instanto.requestfactory.editor.fixture.StringEditor;

/** Mirrors the dynatablerf {@code PersonEditor} shape. */
public final class DynaPersonEditor implements Editor<PersonProxy> {
  public final LeafValueEditor<String> name = new StringEditor();
  public final LeafValueEditor<String> description = new StringEditor();
  public final LeafValueEditor<String> note = new StringEditor();
  public final DynaAddressEditor address = new DynaAddressEditor();
  public final MentorSelector mentor = new MentorSelector();
  public final DynaScheduleEditor classSchedule = new DynaScheduleEditor();
}
