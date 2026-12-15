package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy;
import elemental2.dom.HTMLElement;

/** Plain DOM schedule editor. */
public final class DynaDemoScheduleEditor implements Editor<ScheduleProxy> {
  public final DomSlotListEditor timeSlots;

  public DynaDemoScheduleEditor(HTMLElement parent) {
    timeSlots = new DomSlotListEditor(parent);
  }
}
