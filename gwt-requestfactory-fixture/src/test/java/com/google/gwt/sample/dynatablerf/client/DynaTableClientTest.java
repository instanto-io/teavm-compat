package com.google.gwt.sample.dynatablerf.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gwt.sample.dynatablerf.server.SchoolCalendarService;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory_RfImpl;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy;
import com.google.web.bindery.event.shared.SimpleEventBus;
import com.google.web.bindery.requestfactory.server.RequestFactoryServlet;
import com.google.web.bindery.requestfactory.shared.DefaultProxyStore;
import com.google.web.bindery.requestfactory.shared.EntityProxyChange;
import com.google.web.bindery.requestfactory.shared.EntityProxyId;
import com.google.web.bindery.requestfactory.shared.ProxySerializer;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import com.google.web.bindery.requestfactory.shared.WriteOperation;
import io.instanto.requestfactory.client.RfClient;
import io.instanto.requestfactory.client.RfTransport;
import io.instanto.requestfactory.runtime.RfProxy;
import io.instanto.requestfactory.runtime.RfRuntime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** End-to-end entity proxy slice using the generated RequestFactory classes. */
class DynaTableClientTest {

  private static final String FACTORY =
      "com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory";

  private static Server server;
  private static String url;
  private static DynaTableRequestFactory factory;

  @BeforeAll
  static void start() throws Exception {
    RequestFactoryServlet servlet = new RequestFactoryServlet();
    server = new Server(0);
    ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    context.setContextPath("/");
    context.addServlet(new ServletHolder(servlet), "/app/gwtRequest");
    server.setHandler(context);
    server.start();
    int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    url = "http://127.0.0.1:" + port + "/app/gwtRequest";
    RfRuntime runtime = new RfRuntime(new RfClient(url, FACTORY, new JvmRfTransport(url)));
    factory = new DynaTableRequestFactory_RfImpl(runtime);
  }

  @AfterAll
  static void stop() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @BeforeEach
  void resetData() {
    SchoolCalendarService.reset();
  }

  @Test
  void fetchesRandomPersonAndPeopleList() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    assertEquals("Ada", person.getName());
    assertEquals("Pioneer", person.getDescription());

    List<PersonProxy> people = get(factory.schoolCalendarRequest().getPeople(0, 2, allDays()));
    assertEquals(2, people.size());
    assertTrue(people.stream().anyMatch(p -> "Ada".equals(p.getName())));
  }

  @Test
  void fetchesAddressValueProxy() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson().with("address"));
    assertTrue(person.getAddress() != null);
    assertEquals("1 Ada Street", person.getAddress().getStreet());
  }

  @Test
  void fetchesNestedEntityGraph() {
    PersonProxy person =
        get(factory.schoolCalendarRequest().getRandomPerson().with("mentor", "mentor.mentor"));
    assertTrue(person.getMentor() != null);
    assertEquals("Grace", person.getMentor().getName());
    assertTrue(person.getMentor().getMentor() != null);
  }

  @Test
  void fetchesScheduleValueList() {
    PersonProxy person =
        get(
            factory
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
  void persistsNestedValueProxy() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson().with("address"));
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);

    com.google.gwt.sample.dynatablerf.shared.AddressProxy address =
        context.create(com.google.gwt.sample.dynatablerf.shared.AddressProxy.class);
    address.setStreet("2 New Street");
    address.setCity("Paris");
    address.setState("Ile-de-France");
    address.setZip("75001");
    edited.setAddress(address);

    assertNull(fire(factory.personRequest().persist().using(edited)));

    PersonProxy reloaded = get(factory.find(person.stableId()).with("address"));
    assertTrue(reloaded.getAddress() != null);
    assertEquals("2 New Street", reloaded.getAddress().getStreet());
    assertEquals("Paris", reloaded.getAddress().getCity());
  }

  @Test
  void findsPersonByStableId() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    PersonProxy found = get(factory.find(person.stableId()));
    assertEquals(person.getName(), found.getName());
  }

  @Test
  void editsAndPersistsExistingPerson() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    String originalDescription = person.getDescription();

    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);
    edited.setName("Ada Lovelace");
    edited.setNote("updated");

    Throwable failure = fire(factory.personRequest().persist().using(edited));
    assertNull(failure);

    PersonProxy reloaded = get(factory.find(person.stableId()));
    assertEquals("Ada Lovelace", reloaded.getName());
    assertEquals("updated", reloaded.getNote());
    assertEquals(originalDescription, reloaded.getDescription());
  }

  @Test
  void updateOperationContainsOnlyChangedProperties() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);
    edited.setName("Delta Name");
    edited.setNote(null);

    List<Map<String, Object>> operations =
        runtime().codec().encodeOperations((RfProxy) edited, "UPDATE");
    @SuppressWarnings("unchecked")
    Map<String, Object> properties = (Map<String, Object>) operations.get(0).get("P");

    assertEquals(Set.of("name", "note"), properties.keySet());
    assertEquals("Delta Name", properties.get("name"));
    assertTrue(properties.containsKey("note"));
    assertNull(properties.get("note"));
  }

  @Test
  void nestedUpdateContainsOnlyChangedNestedProperties() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson().with("mentor"));
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);
    PersonProxy mentor = context.edit(person.getMentor());
    mentor.setName("Delta Mentor");
    edited.setMentor(mentor);

    List<Map<String, Object>> operations =
        runtime().codec().encodeOperations((RfProxy) edited, "UPDATE");

    Map<String, Object> rootProperties = properties(operations.get(0));
    assertEquals(Set.of("mentor"), rootProperties.keySet());

    boolean foundMentor = false;
    for (Map<String, Object> operation : operations) {
      if (((RfProxy) mentor).typeToken().equals(operation.get("T"))
          && ((RfProxy) mentor).serverId() != null
          && ((RfProxy) mentor).serverId().equals(operation.get("S"))) {
        foundMentor = true;
        assertEquals("UPDATE", operation.get("O"));
        assertEquals(Set.of("name"), properties(operation).keySet());
        assertEquals("Delta Mentor", properties(operation).get("name"));
      }
    }
    assertTrue(foundMentor);
  }

  @Test
  void batchesMultipleInvocationsIntoOneRequest() {
    CountingTransport transport = new CountingTransport(new JvmRfTransport(url));
    DynaTableRequestFactory local =
        new DynaTableRequestFactory_RfImpl(new RfRuntime(new RfClient(url, FACTORY, transport)));
    DynaTableRequestFactory.SchoolCalendarRequest context = local.schoolCalendarRequest();

    final PersonProxy[] random = new PersonProxy[1];
    final List<PersonProxy>[] people = new List[1];
    context
        .getRandomPerson()
        .to(
            new Receiver<PersonProxy>() {
              @Override
              public void onSuccess(PersonProxy response) {
                random[0] = response;
              }
            });
    context
        .getPeople(0, 10, allDays())
        .to(
            new Receiver<List<PersonProxy>>() {
              @Override
              public void onSuccess(List<PersonProxy> response) {
                people[0] = response;
              }
            });
    context.fire();

    assertEquals(1, transport.count);
    assertTrue(random[0] != null);
    assertTrue(people[0] != null);
    assertEquals(3, people[0].size());
  }

  @Test
  void firesContextEditsWithoutInvocation() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy edited = context.edit(person);
    edited.setNote("context-only edit");

    context.fire();

    PersonProxy reloaded = get(factory.find(person.stableId()));
    assertEquals("context-only edit", reloaded.getNote());
  }

  @Test
  void historyTokensRoundTrip() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());

    String typeToken = factory.getHistoryToken(PersonProxy.class);
    assertEquals(PersonProxy.class, factory.getProxyClass(typeToken));

    String persisted = factory.getHistoryToken(person.stableId());
    EntityProxyId<PersonProxy> parsed = factory.getProxyId(persisted);
    assertEquals(PersonProxy.class, parsed.getProxyClass());
    assertEquals(person.stableId().toString(), parsed.toString());

    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy created = context.create(PersonProxy.class);
    String ephemeral = factory.getHistoryToken(created.stableId());
    EntityProxyId<PersonProxy> parsedEphemeral = factory.getProxyId(ephemeral);
    assertEquals(created.stableId().toString(), parsedEphemeral.toString());
  }

  @Test
  void firesEntityProxyChangeEvents() {
    SimpleEventBus eventBus = new SimpleEventBus();
    factory.initialize(eventBus);
    List<WriteOperation> changes = new ArrayList<>();
    EntityProxyChange.registerForProxyType(
        eventBus,
        PersonProxy.class,
        new EntityProxyChange.Handler<PersonProxy>() {
          @Override
          public void onProxyChange(EntityProxyChange<PersonProxy> event) {
            changes.add(event.getWriteOperation());
          }
        });

    DynaTableRequestFactory.PersonRequest createContext = factory.personRequest();
    PersonProxy created = createContext.create(PersonProxy.class);
    created.setName("Event Person");
    created.setDescription("created");
    created.setNote("event");
    get(createContext.persist().using(created));
    assertTrue(changes.contains(WriteOperation.PERSIST));

    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson());
    DynaTableRequestFactory.PersonRequest editContext = factory.personRequest();
    PersonProxy edited = editContext.edit(person);
    edited.setNote("event edit");
    get(editContext.persist().using(edited));
    assertTrue(changes.contains(WriteOperation.UPDATE));
  }

  @Test
  void invokesServiceLocatorBackedRequest() {
    TimeSlotProxy slot = get(factory.scheduleRequest().createTimeSlot(1, 540, 600));
    assertEquals(1, slot.getDayOfWeek());
    assertEquals(540, slot.getStartMinutes());
    assertEquals(600, slot.getEndMinutes());
  }

  @Test
  void serializesAndRestoresProxies() {
    PersonProxy person = get(factory.schoolCalendarRequest().getRandomPerson().with("address"));
    DefaultProxyStore store = new DefaultProxyStore();
    ProxySerializer serializer = ((DynaTableRequestFactory_RfImpl) factory).getSerializer(store);

    String key = serializer.serialize(person);
    DefaultProxyStore restoredStore = new DefaultProxyStore(store.encode());
    ProxySerializer restoredSerializer =
        ((DynaTableRequestFactory_RfImpl) factory).getSerializer(restoredStore);
    PersonProxy restored = restoredSerializer.deserialize(PersonProxy.class, key);

    assertEquals(person.getName(), restored.getName());
    assertEquals(person.getDescription(), restored.getDescription());
    assertEquals(person.getAddress().getStreet(), restored.getAddress().getStreet());
    assertEquals(person.stableId().toString(), restored.stableId().toString());
  }

  @Test
  void createsAndPersistsNewPerson() {
    DynaTableRequestFactory.SchoolCalendarRequest context = factory.schoolCalendarRequest();
    PersonProxy created = context.create(PersonProxy.class);
    created.setName("New Person");
    created.setDescription("created");
    created.setNote("note");

    Throwable failure = fire(factory.personRequest().persist().using(created));
    assertNull(failure);
    assertTrue(created.stableId() != null);
  }

  private static final class CountingTransport implements RfTransport {
    private final RfTransport delegate;
    private int count;

    private CountingTransport(RfTransport delegate) {
      this.delegate = delegate;
    }

    @Override
    public void send(String target, String payload, Callback callback) {
      count++;
      delegate.send(target, payload, callback);
    }
  }

  private static RfRuntime runtime() {
    return ((DynaTableRequestFactory_RfImpl) factory).runtime();
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> properties(Map<String, Object> operation) {
    return (Map<String, Object>) operation.get("P");
  }

  private static List<Boolean> allDays() {
    return List.of(true, true, true, true, true, true, true);
  }

  private static <T> T get(com.google.web.bindery.requestfactory.shared.Request<T> request) {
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

  private static Throwable fire(
      com.google.web.bindery.requestfactory.shared.Request<Void> request) {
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
