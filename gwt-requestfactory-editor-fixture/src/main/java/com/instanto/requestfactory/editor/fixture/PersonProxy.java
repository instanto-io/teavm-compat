package com.instanto.requestfactory.editor.fixture;

import com.google.web.bindery.requestfactory.shared.ValueProxy;
import java.util.List;

public interface PersonProxy extends ValueProxy {
  String getName();

  void setName(String name);

  String getDescription();

  void setDescription(String description);

  AddressProxy getAddress();

  void setAddress(AddressProxy address);

  List<TimeSlotProxy> getTimeSlots();

  void setTimeSlots(List<TimeSlotProxy> timeSlots);
}
