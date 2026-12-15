package com.instanto.requestfactory.sample;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gwt.sample.dynatablerf.client.JvmRfTransport;
import com.google.web.bindery.requestfactory.server.RequestFactoryServlet;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import com.instanto.requestfactory.sample.domain.TypedService;
import io.instanto.requestfactory.client.RfClient;
import io.instanto.requestfactory.runtime.RfRuntime;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.validation.ConstraintViolation;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Maps, enums, dates, inheritance and polymorphic proxies. */
class TypedGraphClientTest {

  private static final String FACTORY = TypedRequestFactory.class.getName();

  private static Server server;
  private static TypedRequestFactory factory;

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
    String url = "http://127.0.0.1:" + port + "/app/gwtRequest";
    RfRuntime runtime = new RfRuntime(new RfClient(url, FACTORY, new JvmRfTransport(url)));
    factory = new TypedRequestFactory_RfImpl(runtime);
  }

  @AfterAll
  static void stop() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @BeforeEach
  void reset() {
    TypedService.reset();
  }

  @Test
  void fetchesMapEnumAndDate() {
    TypedProxy typed = get(factory.typedRequest().getTyped().with("labels", "color", "created"));
    assertEquals("sample", typed.getLabels().get("kind"));
    assertEquals("instanto", typed.getLabels().get("owner"));
    assertEquals(Color.BLUE, typed.getColor());
    assertEquals(1_700_000_000_000L, typed.getCreated().getTime());
  }

  @Test
  void fetchesEnumListsDateListsAndNumericMapValues() {
    TypedProxy typed =
        get(factory.typedRequest().getTyped().with("palette", "milestones", "scores"));
    assertEquals(Arrays.asList(Color.RED, Color.BLUE), typed.getPalette());
    assertEquals(2, typed.getMilestones().size());
    assertEquals(1_600_000_000_000L, typed.getMilestones().get(0).getTime());
    assertEquals(1_650_000_000_000L, typed.getMilestones().get(1).getTime());
    assertEquals(Integer.valueOf(10), typed.getScores().get("alpha"));
    assertEquals(Integer.valueOf(20), typed.getScores().get("beta"));
  }

  @Test
  void persistsEnumAndDateLists() {
    TypedProxy typed = get(factory.typedRequest().getTyped().with("palette", "milestones"));
    TypedRequestFactory.TypedRequest context = factory.typedRequest();
    TypedProxy edited = context.edit(typed);
    edited.setPalette(Arrays.asList(Color.GREEN, Color.RED));
    edited.setMilestones(Arrays.asList(new Date(1_234_567_890_000L)));

    get(factory.typedRequest().persist(edited));

    TypedProxy reloaded = get(factory.typedRequest().getTyped().with("palette", "milestones"));
    assertEquals(Arrays.asList(Color.GREEN, Color.RED), reloaded.getPalette());
    assertEquals(1, reloaded.getMilestones().size());
    assertEquals(1_234_567_890_000L, reloaded.getMilestones().get(0).getTime());
  }

  @Test
  void reportsInvocationFailure() {
    boolean[] success = new boolean[1];
    ServerFailure[] failure = new ServerFailure[1];
    factory
        .typedRequest()
        .fail("boom")
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                success[0] = true;
              }

              @Override
              public void onFailure(ServerFailure error) {
                failure[0] = error;
              }
            });

    assertFalse(success[0]);
    assertNotNull(failure[0]);
    ServerFailure error = failure[0];
    assertTrue(error.getMessage().contains("boom"));
    assertTrue(error.isFatal());
  }

  @Test
  void reportsConstraintViolations() {
    TypedProxy typed = get(factory.typedRequest().getTyped());
    TypedProxy edited = factory.typedRequest().edit(typed);
    edited.setName("");

    Set<ConstraintViolation<?>> violations = new LinkedHashSet<>();
    Throwable[] failure = new Throwable[1];
    factory
        .typedRequest()
        .persist(edited)
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                failure[0] = new AssertionError("expected a constraint violation");
              }

              @Override
              public void onConstraintViolation(Set<ConstraintViolation<?>> errors) {
                violations.addAll(errors);
              }
            });

    assertNull(failure[0]);
    assertEquals(1, violations.size());
    ConstraintViolation<?> violation = violations.iterator().next();
    assertEquals("name", violation.getPropertyPath().toString());
    assertNotNull(violation.getMessage());
    assertEquals(TypedProxy.class, violation.getRootBeanClass());
    assertSame(edited, violation.getRootBean());
  }

  @Test
  void fetchesMapOfEntityProxies() {
    TypedProxy typed = get(factory.typedRequest().getTyped().with("animals", "animals.values"));
    assertEquals(2, typed.getAnimals().size());

    AnimalProxy dog = typed.getAnimals().get("dog");
    assertInstanceOf(DogProxy.class, dog);
    assertEquals("Rex", dog.getName());
    assertEquals(3, ((DogProxy) dog).getBarks());

    AnimalProxy cat = typed.getAnimals().get("cat");
    assertInstanceOf(CatProxy.class, cat);
    assertEquals("Mog", cat.getName());
    assertTrue(((CatProxy) cat).isIndoor());
  }

  @Test
  void persistsMapOfEntityProxies() {
    TypedProxy typed = get(factory.typedRequest().getTyped().with("animals", "animals.values"));
    TypedRequestFactory.TypedRequest context = factory.typedRequest();
    TypedProxy edited = context.edit(typed);
    DogProxy dog = context.edit((DogProxy) typed.getAnimals().get("dog"));
    dog.setBarks(9);

    Map<String, AnimalProxy> animals = new LinkedHashMap<>(edited.getAnimals());
    animals.put("dog", dog);
    edited.setAnimals(animals);

    get(factory.typedRequest().persist(edited));

    TypedProxy reloaded = get(factory.typedRequest().getTyped().with("animals", "animals.values"));
    assertEquals(9, ((DogProxy) reloaded.getAnimals().get("dog")).getBarks());
  }

  @Test
  void fetchesPolymorphicAnimalList() {
    List<AnimalProxy> animals = get(factory.typedRequest().getAnimals());
    assertEquals(2, animals.size());

    AnimalProxy first = animals.get(0);
    assertInstanceOf(DogProxy.class, first);
    DogProxy dog = (DogProxy) first;
    assertEquals("Rex", dog.getName());
    assertEquals(3, dog.getBarks());

    AnimalProxy second = animals.get(1);
    assertInstanceOf(CatProxy.class, second);
    CatProxy cat = (CatProxy) second;
    assertEquals("Mog", cat.getName());
    assertTrue(cat.isIndoor());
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
}
