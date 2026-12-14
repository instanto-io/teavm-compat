package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gwt.editor.client.EditorContext;
import com.google.gwt.editor.client.EditorVisitor;
import com.google.gwt.sample.dynatablerf.shared.AddressProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy_RfImpl;
import com.instanto.requestfactory.editor.fixture.FakeContext;
import com.instanto.requestfactory.editor.fixture.dynatable.DynaPersonEditor;
import com.instanto.requestfactory.editor.fixture.dynatable.DynaPersonEditorDriver_RfEditorDriver;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** Compiles the dynatablerf-shaped editor workflow under TeaVM. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class DynaPersonEditorTeaVmTest {

  @Test
  public void editsNestedCompositeAndValueAwareEditors() {
    PersonProxy_RfImpl person = samplePerson();
    DynaPersonEditor editor = new DynaPersonEditor();
    DynaPersonEditorDriver_RfEditorDriver driver = new DynaPersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);
    driver.display(person);

    assertEquals("Ada Lovelace", editor.name.getValue());
    assertEquals("London", editor.address.city.getValue());
    assertEquals("Mentor", editor.mentor.subEditor().name.getValue());
    assertEquals(2, editor.classSchedule.timeSlots.getSlots().size());

    driver.edit(person, new FakeContext());
    assertFalse(driver.isDirty());
    editor.address.city.setValue("Paris");
    editor.mentor.subEditor().name.setValue("New Mentor");
    driver.flush();
    assertEquals("Paris", person.getAddress().getCity());
    assertEquals("New Mentor", person.getMentor().getName());
    assertFalse(driver.isDirty());

    editor.mentor.asEditor().setValue(null);
    driver.flush();
    assertNull(person.getMentor());
    assertTrue(driver.getPaths().length == 9);

    final java.util.List<String> visited = new ArrayList<>();
    driver.accept(
        new EditorVisitor() {
          @Override
          public <T> boolean visit(EditorContext<T> ctx) {
            visited.add(ctx.getAbsolutePath());
            return true;
          }
        });
    assertTrue(visited.contains(""));
    assertTrue(visited.contains("mentor"));
    assertTrue(visited.contains("classSchedule.timeSlots"));
  }

  private static PersonProxy_RfImpl samplePerson() {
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
