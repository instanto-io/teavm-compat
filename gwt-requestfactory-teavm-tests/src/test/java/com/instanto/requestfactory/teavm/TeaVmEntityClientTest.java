package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gwt.core.client.GWT;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** TeaVM-compiled client talking to a stock RequestFactoryServlet. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class TeaVmEntityClientTest {

  private static final int PORT = 18123;
  private static final String BASE = "http://localhost:" + PORT + "/app/gwtRequest";

  private DynaTableRequestFactory factory() {
    DynaTableRequestFactory factory = GWT.create(DynaTableRequestFactory.class);
    factory.initialize(null, new SyncRequestTransport(BASE));
    return factory;
  }

  @Test
  public void fetchesRandomPerson() {
    PersonProxy person = get(factory().schoolCalendarRequest().getRandomPerson());
    assertEquals("Ada", person.getName());
  }

  @Test
  public void fetchesNestedValueProxy() {
    PersonProxy person = get(factory().schoolCalendarRequest().getRandomPerson().with("address"));
    assertTrue(person.getAddress() != null);
    assertEquals("1 Ada Street", person.getAddress().getStreet());
  }

  @Test
  public void fetchesNestedEntityGraph() {
    PersonProxy person =
        get(factory().schoolCalendarRequest().getRandomPerson().with("mentor", "mentor.mentor"));
    assertTrue(person.getMentor() != null);
    assertEquals("Grace", person.getMentor().getName());
    assertTrue(person.getMentor().getMentor() != null);
  }

  @Test
  public void fetchesScheduleValueList() {
    PersonProxy person =
        get(
            factory()
                .schoolCalendarRequest()
                .getRandomPerson()
                .with("classSchedule", "classSchedule.timeSlots"));
    assertTrue(person.getClassSchedule() != null);
    assertEquals(2, person.getClassSchedule().getTimeSlots().size());
    assertTrue(
        person.getClassSchedule().getTimeSlots().stream()
            .anyMatch(slot -> slot.getDayOfWeek() == 1));
    assertTrue(
        person.getClassSchedule().getTimeSlots().stream()
            .anyMatch(slot -> slot.getDayOfWeek() == 3));
  }

  @Test
  public void findsByStableId() {
    DynaTableRequestFactory factory = factory();
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    PersonProxy found = get(factory.find(person.stableId()));
    assertEquals(person.getName(), found.getName());
  }

  @Test
  public void editsAndPersists() {
    DynaTableRequestFactory factory = factory();
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);
    edited.setName("TeaVM Person");
    assertNull(fire(factory.personRequest().persist().using(edited)));

    PersonProxy reloaded = get(factory.find(person.stableId()));
    assertEquals("TeaVM Person", reloaded.getName());
  }

  @Test
  public void fetchesPeopleList() {
    List<PersonProxy> people = get(factory().schoolCalendarRequest().getPeople(0, 2, allDays()));
    assertEquals(2, people.size());
    assertTrue(people.get(0).getName() != null);
  }

  private static List<Boolean> allDays() {
    return java.util.Arrays.asList(true, true, true, true, true, true, true);
  }

  private static <T> T get(Request<T> request) {
    Object[] result = new Object[1];
    Throwable[] failure = new Throwable[1];
    request.fire(
        new Receiver<T>() {
          @Override
          public void onSuccess(T response) {
            result[0] = response;
          }

          @Override
          public void onFailure(ServerFailure error) {
            failure[0] = new IllegalStateException(error.getMessage());
          }
        });
    if (failure[0] != null) {
      throw (RuntimeException) failure[0];
    }
    return (T) result[0];
  }

  private static Throwable fire(Request<Void> request) {
    Throwable[] failure = new Throwable[1];
    request.fire(
        new Receiver<Void>() {
          @Override
          public void onSuccess(Void response) {}

          @Override
          public void onFailure(ServerFailure error) {
            failure[0] = new IllegalStateException(error.getMessage());
          }
        });
    return failure[0];
  }
}
