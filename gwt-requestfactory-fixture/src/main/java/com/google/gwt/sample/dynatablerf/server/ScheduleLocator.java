package com.google.gwt.sample.dynatablerf.server;

import com.google.gwt.sample.dynatablerf.domain.Schedule;
import com.google.web.bindery.requestfactory.shared.Locator;

/** Locator for the Schedule entity proxy. */
public class ScheduleLocator extends Locator<Schedule, Integer> {

  @Override
  public Schedule create(Class<? extends Schedule> clazz) {
    return new Schedule();
  }

  @Override
  public Schedule find(Class<? extends Schedule> clazz, Integer id) {
    return SchoolCalendarService.findSchedule(id);
  }

  @Override
  public Class<Schedule> getDomainType() {
    return Schedule.class;
  }

  @Override
  public Integer getId(Schedule domainObject) {
    return domainObject.getKey();
  }

  @Override
  public Class<Integer> getIdType() {
    return Integer.class;
  }

  @Override
  public Object getVersion(Schedule domainObject) {
    return domainObject.getRevision();
  }
}
