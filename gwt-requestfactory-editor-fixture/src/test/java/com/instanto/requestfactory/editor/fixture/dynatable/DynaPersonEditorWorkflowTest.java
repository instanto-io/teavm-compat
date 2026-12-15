package com.instanto.requestfactory.editor.fixture.dynatable;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gwt.sample.dynatablerf.shared.AddressProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy_RfImpl;
import com.instanto.requestfactory.editor.fixture.FakeContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Exercises the dynatablerf {@code PersonEditor} shape: nested editors, {@code IsEditor} + {@code
 * OptionalFieldEditor}, and a {@code ValueAwareEditor} list widget.
 */
class DynaPersonEditorWorkflowTest {

  @Test
  void displaysEditsAndFlushesThePersonGraph() {
    PersonProxy_RfImpl person = samplePerson();
    DynaPersonEditor editor = new DynaPersonEditor();
    DynaPersonEditorDriver_RfEditorDriver driver = new DynaPersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);

    driver.display(person);

    assertEquals("Ada Lovelace", editor.name.getValue());
    assertEquals("Pioneer", editor.description.getValue());
    assertEquals("1 Analytical Way", editor.address.street.getValue());
    assertEquals("London", editor.address.city.getValue());
    assertEquals("Mentor", editor.mentor.subEditor().name.getValue());
    assertEquals(2, editor.classSchedule.timeSlots.getSlots().size());
    assertEquals(1, editor.classSchedule.timeSlots.setValueCalls);

    driver.edit(person, new FakeContext());
    assertFalse(driver.isDirty());

    editor.name.setValue("Grace Hopper");
    editor.address.city.setValue("Paris");
    editor.mentor.subEditor().name.setValue("New Mentor");
    editor.classSchedule.timeSlots.add(timeSlot(5, 540, 600));
    assertTrue(driver.isDirty());

    driver.flush();

    assertEquals("Grace Hopper", person.getName());
    assertEquals("Paris", person.getAddress().getCity());
    assertEquals("New Mentor", person.getMentor().getName());
    assertEquals(3, person.getClassSchedule().getTimeSlots().size());
    assertEquals(1, editor.classSchedule.timeSlots.flushCalls);
    assertFalse(driver.isDirty());

    assertArrayEquals(
        new String[] {
          "name",
          "description",
          "note",
          "address.street",
          "address.city",
          "address.state",
          "address.zip",
          "mentor",
          "classSchedule.timeSlots"
        },
        driver.getPaths());
  }

  @Test
  void optionalMentorCanBeCleared() {
    PersonProxy_RfImpl person = samplePerson();
    DynaPersonEditor editor = new DynaPersonEditor();
    DynaPersonEditorDriver_RfEditorDriver driver = new DynaPersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.edit(person, new FakeContext());

    assertNotNull(person.getMentor());
    editor.mentor.asEditor().setValue(null);
    assertTrue(driver.isDirty());

    driver.flush();

    assertNull(person.getMentor());
    assertFalse(driver.isDirty());
  }

  @Test
  void attachesDelegatesToCompositeAndValueAwareEditors() {
    PersonProxy_RfImpl person = samplePerson();
    DynaPersonEditor editor = new DynaPersonEditor();
    DynaPersonEditorDriver_RfEditorDriver driver = new DynaPersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.display(person);

    assertNotNull(editor.mentor.subEditor().delegate);
    assertEquals("mentor", editor.mentor.subEditor().delegate.getPath());
    assertNotNull(editor.classSchedule.timeSlots.getDelegate());
    assertEquals("classSchedule.timeSlots", editor.classSchedule.timeSlots.getDelegate().getPath());
  }

  private static PersonProxy_RfImpl samplePerson() {
    AddressProxy_RfImpl address = new AddressProxy_RfImpl();
    address.setStreet("1 Analytical Way");
    address.setCity("London");
    address.setState("LDN");
    address.setZip("N1");

    ScheduleProxy_RfImpl schedule = new ScheduleProxy_RfImpl();
    List<TimeSlotProxy> slots =
        new ArrayList<>(Arrays.asList(timeSlot(1, 480, 540), timeSlot(3, 600, 660)));
    schedule.setTimeSlots(slots);

    PersonProxy_RfImpl mentor = new PersonProxy_RfImpl();
    mentor.setName("Mentor");

    PersonProxy_RfImpl person = new PersonProxy_RfImpl();
    person.setName("Ada Lovelace");
    person.setDescription("Pioneer");
    person.setNote("First programmer");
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
