package com.instanto.requestfactory.editor.fixture;

public final class PersonProxyImpl implements PersonProxy {
  private String name;
  private String description;
  private AddressProxy address;
  private java.util.List<TimeSlotProxy> timeSlots;

  @Override
  public String getName() {
    return name;
  }

  @Override
  public void setName(String name) {
    this.name = name;
  }

  @Override
  public String getDescription() {
    return description;
  }

  @Override
  public void setDescription(String description) {
    this.description = description;
  }

  @Override
  public AddressProxy getAddress() {
    return address;
  }

  @Override
  public void setAddress(AddressProxy address) {
    this.address = address;
  }

  @Override
  public java.util.List<TimeSlotProxy> getTimeSlots() {
    return timeSlots;
  }

  @Override
  public void setTimeSlots(java.util.List<TimeSlotProxy> timeSlots) {
    this.timeSlots = timeSlots;
  }
}
