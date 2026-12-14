package com.google.gwt.sample.dynatablerf.server;

import com.google.gwt.sample.dynatablerf.domain.Address;
import com.google.gwt.sample.dynatablerf.domain.Person;
import com.google.gwt.sample.dynatablerf.domain.Schedule;
import com.google.gwt.sample.dynatablerf.domain.TimeSlot;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** In-memory backing service for the RequestFactory fixture. */
public final class SchoolCalendarService {

  private static final Map<String, Person> PEOPLE = new LinkedHashMap<>();
  private static final Map<Integer, Schedule> SCHEDULES = new LinkedHashMap<>();
  private static int nextId = 0;
  private static int nextScheduleKey = 0;

  static {
    reset();
  }

  private SchoolCalendarService() {}

  public static Person getRandomPerson() {
    return PEOPLE.values().iterator().next();
  }

  public static List<Person> getPeople(int startIndex, int maxCount, List<Boolean> dayFilter) {
    List<Person> all = new ArrayList<>(PEOPLE.values());
    int from = Math.min(startIndex, all.size());
    int to = Math.min(from + maxCount, all.size());
    return new ArrayList<>(all.subList(from, to));
  }

  public static void reset() {
    PEOPLE.clear();
    SCHEDULES.clear();
    nextId = 0;
    nextScheduleKey = 0;
    persist(person("Ada", "Pioneer"));
    persist(person("Grace", "Compiler"));
    persist(person("Alan", "Machine"));
    Person ada = PEOPLE.get("1");
    Person grace = PEOPLE.get("2");
    if (ada != null && grace != null) {
      ada.setMentor(grace);
      grace.setMentor(ada);
    }
  }

  public static Schedule findSchedule(Integer key) {
    return SCHEDULES.get(key);
  }

  public static Person findPerson(String id) {
    return PEOPLE.get(id);
  }

  public static void persist(Person person) {
    if (person.getId() == null) {
      person.setId(Integer.toString(++nextId));
    }
    person.setVersion(person.getVersion() == null ? 1 : person.getVersion() + 1);
    Person existing = PEOPLE.get(person.getId());
    PEOPLE.put(person.getId(), existing == null ? person : merge(existing, person));
  }

  private static Person merge(Person existing, Person update) {
    existing.setName(update.getName());
    existing.setDescription(update.getDescription());
    existing.setNote(update.getNote());
    existing.setAddress(update.getAddress());
    existing.setClassSchedule(update.getClassSchedule());
    existing.setMentor(update.getMentor());
    existing.setVersion(update.getVersion());
    return existing;
  }

  private static Person person(String name, String description) {
    Person person = new Person();
    person.setName(name);
    person.setDescription(description);
    person.setNote("note for " + name);
    Address address = new Address();
    address.setId(name.toLowerCase());
    address.setVersion(1);
    address.setStreet("1 " + name + " Street");
    address.setCity("London");
    address.setState("Greater London");
    address.setZip("EC1A 1BB");
    person.setAddress(address);

    Schedule schedule = new Schedule();
    schedule.setKey(++nextScheduleKey);
    schedule.setRevision(1);
    List<TimeSlot> slots = new ArrayList<>();
    slots.add(new TimeSlot(1, 9 * 60, 10 * 60));
    slots.add(new TimeSlot(3, 14 * 60, 15 * 60));
    schedule.setTimeSlots(slots);
    person.setClassSchedule(schedule);
    SCHEDULES.put(schedule.getKey(), schedule);
    return person;
  }
}
