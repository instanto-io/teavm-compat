package com.instanto.requestfactory.editor.fixture;

import com.google.web.bindery.requestfactory.shared.ValueProxy;

public interface TimeSlotProxy extends ValueProxy {
  Integer getDayOfWeek();

  void setDayOfWeek(Integer dayOfWeek);
}
