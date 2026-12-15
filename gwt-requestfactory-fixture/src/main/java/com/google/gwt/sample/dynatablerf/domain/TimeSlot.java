package com.google.gwt.sample.dynatablerf.domain;

/** Simplified TimeSlot domain type for the dynatablerf proxy. */
public class TimeSlot {

  private int dayOfWeek;
  private int startMinutes;
  private int endMinutes;

  public TimeSlot() {}

  public TimeSlot(int dayOfWeek, int startMinutes, int endMinutes) {
    this.dayOfWeek = dayOfWeek;
    this.startMinutes = startMinutes;
    this.endMinutes = endMinutes;
  }

  public int getDayOfWeek() {
    return dayOfWeek;
  }

  public void setDayOfWeek(int dayOfWeek) {
    this.dayOfWeek = dayOfWeek;
  }

  public int getStartMinutes() {
    return startMinutes;
  }

  public void setStartMinutes(int startMinutes) {
    this.startMinutes = startMinutes;
  }

  public int getEndMinutes() {
    return endMinutes;
  }

  public void setEndMinutes(int endMinutes) {
    this.endMinutes = endMinutes;
  }

  public String getDescription() {
    return dayOfWeek + ":" + startMinutes + "-" + endMinutes;
  }
}
