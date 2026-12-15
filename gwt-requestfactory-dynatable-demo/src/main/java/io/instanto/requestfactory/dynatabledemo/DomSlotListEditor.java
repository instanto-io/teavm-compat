package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.ValueAwareEditor;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLElement;
import java.util.List;

/**
 * Mirrors the dynatablerf {@code TimeSlotListWidget}: a value-aware editor for the schedule's slot
 * list.
 */
public final class DomSlotListEditor implements ValueAwareEditor<List<TimeSlotProxy>> {

  private static final String[] DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

  private final HTMLElement container;
  private List<TimeSlotProxy> slots;
  private EditorDelegate<List<TimeSlotProxy>> delegate;

  public DomSlotListEditor(HTMLElement parent) {
    container = (HTMLElement) DomGlobal.document.createElement("div");
    container.className = "slot-list";
    parent.appendChild(container);
  }

  @Override
  public void setValue(List<TimeSlotProxy> value) {
    slots = value;
    render();
  }

  @Override
  public void flush() {}

  @Override
  public void onPropertyChange(String... paths) {}

  @Override
  public void setDelegate(EditorDelegate<List<TimeSlotProxy>> delegate) {
    this.delegate = delegate;
  }

  private void render() {
    container.textContent = "";
    if (slots == null || slots.isEmpty()) {
      HTMLElement empty = (HTMLElement) DomGlobal.document.createElement("div");
      empty.className = "muted";
      empty.textContent = "No time slots";
      container.appendChild(empty);
      return;
    }
    for (int i = 0; i < slots.size(); i++) {
      final int index = i;
      TimeSlotProxy slot = slots.get(i);
      HTMLElement row = (HTMLElement) DomGlobal.document.createElement("div");
      row.className = "slot";
      HTMLElement text = (HTMLElement) DomGlobal.document.createElement("span");
      text.textContent =
          dayName(slot.getDayOfWeek())
              + " "
              + minutes(slot.getStartMinutes())
              + "\u2013"
              + minutes(slot.getEndMinutes());
      row.appendChild(text);
      HTMLElement remove = (HTMLElement) DomGlobal.document.createElement("button");
      remove.className = "danger small";
      remove.textContent = "Remove";
      remove.addEventListener(
          "click",
          event -> {
            slots.remove(index);
            render();
          });
      row.appendChild(remove);
      container.appendChild(row);
    }
  }

  private static String dayName(int day) {
    return day >= 0 && day < DAYS.length ? DAYS[day] : "?";
  }

  private static String minutes(int total) {
    int hour = total / 60;
    int minute = total % 60;
    String suffix = hour < 12 ? "AM" : "PM";
    int display = hour % 12 == 0 ? 12 : hour % 12;
    return display + ":" + (minute < 10 ? "0" + minute : Integer.toString(minute)) + " " + suffix;
  }
}
