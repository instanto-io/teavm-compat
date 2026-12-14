package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.ValueAwareEditor;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy;
import java.util.List;

/**
 * Mirrors the dynatablerf {@code TimeSlotListWidget}: a widget that owns a list value directly and
 * reports changes in {@code flush()}.
 */
public final class SlotListEditor implements ValueAwareEditor<List<TimeSlotProxy>> {

  private List<TimeSlotProxy> slots;
  private EditorDelegate<List<TimeSlotProxy>> delegate;
  public int setValueCalls;
  public int flushCalls;

  @Override
  public void setValue(List<TimeSlotProxy> value) {
    slots = value;
    setValueCalls++;
  }

  @Override
  public void flush() {
    flushCalls++;
  }

  @Override
  public void onPropertyChange(String... paths) {}

  @Override
  public void setDelegate(EditorDelegate<List<TimeSlotProxy>> delegate) {
    this.delegate = delegate;
  }

  public List<TimeSlotProxy> getSlots() {
    return slots;
  }

  public EditorDelegate<List<TimeSlotProxy>> getDelegate() {
    return delegate;
  }

  public void add(TimeSlotProxy slot) {
    if (slots != null) {
      slots.add(slot);
    }
  }
}
