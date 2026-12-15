package com.google.gwt.sample.dynatablerf.domain;

import java.util.ArrayList;
import java.util.List;

/** Simplified Schedule domain type for the dynatablerf proxy. */
public class Schedule {

  private Integer key;
  private Integer revision;
  private List<TimeSlot> timeSlots = new ArrayList<>();

  public Integer getKey() {
    return key;
  }

  public void setKey(Integer key) {
    this.key = key;
  }

  public Integer getRevision() {
    return revision;
  }

  public void setRevision(Integer revision) {
    this.revision = revision;
  }

  public List<TimeSlot> getTimeSlots() {
    return timeSlots;
  }

  public void setTimeSlots(List<TimeSlot> timeSlots) {
    this.timeSlots = new ArrayList<>(timeSlots);
  }

  public String getDescription(List<Boolean> daysFilter) {
    StringBuilder out = new StringBuilder();
    for (TimeSlot slot : timeSlots) {
      if (daysFilter == null
          || (slot.getDayOfWeek() < daysFilter.size() && daysFilter.get(slot.getDayOfWeek()))) {
        if (out.length() > 0) {
          out.append(", ");
        }
        out.append(slot.getDescription());
      }
    }
    return out.toString();
  }
}
