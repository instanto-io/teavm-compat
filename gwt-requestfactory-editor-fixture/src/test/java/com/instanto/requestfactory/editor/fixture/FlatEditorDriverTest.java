package com.instanto.requestfactory.editor.fixture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.web.bindery.requestfactory.shared.BaseProxy;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.Violation;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class FlatEditorDriverTest {

  @Test
  void displaysEditsAndFlushesFlatProperties() {
    AddressProxyImpl address = new AddressProxyImpl();
    address.setCity("London");
    TimeSlotProxyImpl firstSlot = new TimeSlotProxyImpl();
    firstSlot.setDayOfWeek(1);
    TimeSlotProxyImpl secondSlot = new TimeSlotProxyImpl();
    secondSlot.setDayOfWeek(3);
    PersonProxyImpl proxy = new PersonProxyImpl();
    proxy.setName("Ada");
    proxy.setDescription("Pioneer");
    proxy.setAddress(address);
    proxy.setTimeSlots(new java.util.ArrayList<>(java.util.Arrays.asList(firstSlot, secondSlot)));

    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);

    driver.display(proxy);
    assertEquals("Ada", editor.name.getValue());
    assertEquals("Pioneer", editor.summary.getValue());
    assertEquals("London", editor.address.city.getValue());
    assertEquals(2, editor.timeSlots.getEditors().size());
    assertEquals(Integer.valueOf(1), editor.timeSlots.getEditors().get(0).dayOfWeek.getValue());
    assertEquals("timeSlots", editor.timeSlots.getEditors().get(0).delegate.getPath());

    driver.edit(proxy, new FakeContext());
    assertFalse(driver.isDirty());
    editor.name.setValue("Grace");
    editor.summary.setValue("Compiler");
    editor.address.city.setValue("Paris");
    editor.timeSlots.getEditors().get(0).dayOfWeek.setValue(9);
    assertTrue(driver.isDirty());
    driver.flush();

    assertEquals("Grace", proxy.getName());
    assertEquals("Compiler", proxy.getDescription());
    assertEquals("Paris", proxy.getAddress().getCity());
    assertEquals(Integer.valueOf(9), proxy.getTimeSlots().get(0).getDayOfWeek());
    assertFalse(driver.isDirty());
    assertArrayEquals(
        new String[] {"name", "description", "address.city", "timeSlots"}, driver.getPaths());
  }

  @Test
  void propagatesEditorDelegate() {
    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);

    assertTrue(editor.delegate != null);
    assertTrue(editor.address.delegate != null);
    assertEquals("address", editor.address.delegate.getPath());

    editor.delegate.recordError("bad value", null, "user-data");
    assertTrue(driver.hasErrors());
    assertEquals("bad value", driver.getErrors().get(0).getMessage());
    assertEquals("user-data", driver.getErrors().get(0).getUserData());

    editor.delegate.setDirty(true);
    assertTrue(driver.isDirty());
  }

  @Test
  void exposesViolationsAsEditorErrors() {
    PersonEditor editor = new PersonEditor();
    PersonEditorDriver_RfEditorDriver driver = new PersonEditorDriver_RfEditorDriver();
    driver.initialize(editor);

    Violation violation =
        new Violation() {
          @Override
          public BaseProxy getInvalidProxy() {
            return null;
          }

          @Override
          public String getMessage() {
            return "must not be null";
          }

          @Override
          public BaseProxy getOriginalProxy() {
            return null;
          }

          @Override
          public String getPath() {
            return "name";
          }

          @Override
          public EntityProxyId<?> getProxyId() {
            return null;
          }
        };

    assertTrue(driver.setViolations(Collections.singleton(violation)));
    assertTrue(driver.hasErrors());
    assertEquals(1, driver.getErrors().size());
    assertEquals("name", driver.getErrors().get(0).getPath());
    assertEquals("must not be null", driver.getErrors().get(0).getMessage());
  }
}
