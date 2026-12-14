package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy;

/** Mirrors the dynatablerf {@code ScheduleEditor}. */
public final class DynaScheduleEditor implements Editor<ScheduleProxy> {
  public final SlotListEditor timeSlots = new SlotListEditor();
}
