package com.instanto.requestfactory.editor.fixture;

public final class TimeSlotProxyImpl implements TimeSlotProxy {
  private Integer dayOfWeek;

  @Override
  public Integer getDayOfWeek() {
    return dayOfWeek;
  }

  @Override
  public void setDayOfWeek(Integer dayOfWeek) {
    this.dayOfWeek = dayOfWeek;
  }
}
