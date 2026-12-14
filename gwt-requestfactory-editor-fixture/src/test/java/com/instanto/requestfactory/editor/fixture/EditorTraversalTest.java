package com.instanto.requestfactory.editor.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gwt.editor.client.EditorContext;
import com.google.gwt.editor.client.EditorVisitor;
import com.google.gwt.event.shared.HandlerRegistration;
import com.google.gwt.sample.dynatablerf.shared.AddressProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy_RfImpl;
import com.instanto.requestfactory.editor.fixture.dynatable.DynaPersonEditor;
import com.instanto.requestfactory.editor.fixture.dynatable.DynaPersonEditorDriver_RfEditorDriver;
import io.instanto.requestfactory.editor.RfEditorDelegate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Covers EditorVisitor traversal and delegate subscription. */
class EditorTraversalTest {

  @Test
  void visitsTheEditorHierarchy() {
    PersonProxyImpl proxy = new PersonProxyImpl();
    proxy.setName("Ada");
    proxy.setDescription("Pioneer");
    AddressProxyImpl address = new AddressProxyImpl();
    address.setCity("London");
    proxy.setAddress(address);
    proxy.setTimeSlots(new ArrayList<>(Arrays.asList(new TimeSlotProxyImpl())));

    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.edit(proxy, new FakeContext());

    final List<String> visited = new ArrayList<>();
    driver.accept(
        new EditorVisitor() {
          @Override
          public <T> boolean visit(EditorContext<T> ctx) {
            visited.add(ctx.getAbsolutePath());
            return true;
          }
        });

    assertEquals(
        Arrays.asList("", "name", "description", "address.city", "address", "timeSlots"), visited);
  }

  @Test
  void exposesModelValuesAndAllowsWrites() {
    PersonProxyImpl proxy = new PersonProxyImpl();
    proxy.setName("Ada");
    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.edit(proxy, new FakeContext());

    final boolean[] sawName = new boolean[1];
    driver.accept(
        new EditorVisitor() {
          @Override
          @SuppressWarnings("unchecked")
          public <T> boolean visit(EditorContext<T> ctx) {
            if ("name".equals(ctx.getAbsolutePath())) {
              sawName[0] = true;
              assertEquals("Ada", ctx.getFromModel());
              assertTrue(ctx.canSetInModel());
              assertNotNull(ctx.asLeafValueEditor());
              assertNull(ctx.getEditorDelegate());
              ctx.setInModel((T) "Changed");
            }
            if (EditorContext.ROOT_PATH.equals(ctx.getAbsolutePath())) {
              assertNotNull(ctx.getEditorDelegate());
              assertEquals("", ctx.getEditorDelegate().getPath());
            }
            return true;
          }
        });

    assertTrue(sawName[0]);
    assertEquals("Changed", proxy.getName());
  }

  @Test
  void traversesSyntheticCompositeSubEditor() {
    PersonProxy_RfImpl person = dynaPerson();
    DynaPersonEditor editor = new DynaPersonEditor();
    DynaPersonEditorDriver_RfEditorDriver driver = new DynaPersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.edit(person, new FakeContext());

    final List<String> synthetic = new ArrayList<>();
    final boolean[] sawComposite = new boolean[1];
    driver.accept(
        new EditorVisitor() {
          @Override
          public <T> boolean visit(EditorContext<T> ctx) {
            if ("mentor".equals(ctx.getAbsolutePath())) {
              assertNotNull(ctx.asCompositeEditor());
              sawComposite[0] = true;
              ctx.traverseSyntheticCompositeEditor(
                  new EditorVisitor() {
                    @Override
                    public <U> boolean visit(EditorContext<U> sub) {
                      synthetic.add(sub.getAbsolutePath());
                      return true;
                    }
                  });
            }
            return true;
          }
        });

    assertTrue(sawComposite[0]);
    assertTrue(synthetic.contains("mentor"));
  }

  @Test
  void delegateSubscriptionCanBeRemoved() {
    RfEditorDelegate<Object> delegate = new RfEditorDelegate<>("name");
    assertFalse(delegate.isSubscribed());

    HandlerRegistration registration = delegate.subscribe();
    assertNotNull(registration);
    assertTrue(delegate.isSubscribed());

    registration.removeHandler();
    assertFalse(delegate.isSubscribed());
  }

  private static PersonProxy_RfImpl dynaPerson() {
    AddressProxy_RfImpl address = new AddressProxy_RfImpl();
    address.setCity("London");
    ScheduleProxy_RfImpl schedule = new ScheduleProxy_RfImpl();
    schedule.setTimeSlots(
        new ArrayList<>(Arrays.asList(timeSlot(1, 480, 540), timeSlot(3, 600, 660))));
    PersonProxy_RfImpl mentor = new PersonProxy_RfImpl();
    mentor.setName("Mentor");
    PersonProxy_RfImpl person = new PersonProxy_RfImpl();
    person.setName("Ada Lovelace");
    person.setAddress(address);
    person.setClassSchedule(schedule);
    person.setMentor(mentor);
    return person;
  }

  private static TimeSlotProxy_RfImpl timeSlot(int day, int start, int end) {
    TimeSlotProxy_RfImpl slot = new TimeSlotProxy_RfImpl();
    slot.setDayOfWeek(day);
    slot.setStartMinutes(start);
    slot.setEndMinutes(end);
    return slot;
  }
}
