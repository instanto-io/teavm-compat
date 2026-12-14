package com.google.gwt.sample.dynatablerf.domain;

import com.google.gwt.sample.dynatablerf.server.SchoolCalendarService;

/** Simplified version of the GWT dynatablerf Person domain type. */
public class Person {

  private String id;
  private Integer version = 0;
  private String name;
  private String description;
  private String note;
  private Address address;
  private Schedule classSchedule;
  private Person mentor;

  public static Person findPerson(String id) {
    return SchoolCalendarService.findPerson(id);
  }

  public static Person createPerson() {
    return new Person();
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note;
  }

  public Address getAddress() {
    return address;
  }

  public void setAddress(Address address) {
    this.address = address;
  }

  public Schedule getClassSchedule() {
    return classSchedule;
  }

  public void setClassSchedule(Schedule classSchedule) {
    this.classSchedule = classSchedule;
  }

  public Person getMentor() {
    return mentor;
  }

  public void setMentor(Person mentor) {
    this.mentor = mentor;
  }

  public String getScheduleDescription() {
    return classSchedule == null ? "" : classSchedule.getDescription(null);
  }

  public void persist() {
    SchoolCalendarService.persist(this);
  }

  public Person makeCopy() {
    Person copy = new Person();
    copy.id = id;
    copy.version = version;
    copy.name = name;
    copy.description = description;
    copy.note = note;
    copy.address = address;
    copy.classSchedule = classSchedule;
    copy.mentor = mentor;
    return copy;
  }

  @Override
  public String toString() {
    return "Person[id=" + id + ", name=" + name + ", version=" + version + "]";
  }
}
