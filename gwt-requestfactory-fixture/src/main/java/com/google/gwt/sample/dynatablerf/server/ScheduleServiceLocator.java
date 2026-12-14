package com.google.gwt.sample.dynatablerf.server;

import com.google.web.bindery.requestfactory.shared.ServiceLocator;

/** Locator-backed Schedule service used by {@code ScheduleRequest}. */
public class ScheduleServiceLocator implements ServiceLocator {

  @Override
  public Object getInstance(Class<?> clazz) {
    return new ScheduleService();
  }
}
