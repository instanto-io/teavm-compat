package com.google.gwt.sample.dynatablerf.server;

import com.google.gwt.sample.dynatablerf.domain.TimeSlot;

/** Service behind ScheduleRequest.createTimeSlot. */
public final class ScheduleService {

  public ScheduleService() {}

  public TimeSlot createTimeSlot(int zeroBasedDayOfWeek, int startMinutes, int endMinutes) {
    return new TimeSlot(zeroBasedDayOfWeek, startMinutes, endMinutes);
  }
}
