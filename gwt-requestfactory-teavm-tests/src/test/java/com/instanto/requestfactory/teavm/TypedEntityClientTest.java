package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.google.gwt.core.client.GWT;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import com.instanto.requestfactory.sample.AnimalProxy;
import com.instanto.requestfactory.sample.CatProxy;
import com.instanto.requestfactory.sample.Color;
import com.instanto.requestfactory.sample.DogProxy;
import com.instanto.requestfactory.sample.TypedProxy;
import com.instanto.requestfactory.sample.TypedRequestFactory;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.validation.ConstraintViolation;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** TeaVM client for maps, enums, dates, inheritance and polymorphic proxies. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class TypedEntityClientTest {

  private static final String BASE =
      "http://localhost:" + RequestFactoryBrowserSuite.PORT + "/app/gwtRequest";
  private static final String FACTORY = TypedRequestFactory.class.getName();

  private TypedRequestFactory factory() {
    TypedRequestFactory factory = GWT.create(TypedRequestFactory.class);
    factory.initialize(null, new SyncRequestTransport(BASE));
    return factory;
  }

  @Test
  public void fetchesMapEnumAndDate() {
    TypedProxy typed = get(factory().typedRequest().getTyped().with("labels", "color", "created"));
    assertEquals("sample", typed.getLabels().get("kind"));
    assertEquals("instanto", typed.getLabels().get("owner"));
    assertEquals(Color.BLUE, typed.getColor());
    assertEquals(1_700_000_000_000L, typed.getCreated().getTime());
  }

  @Test
  public void fetchesEnumListsDateListsAndNumericMapValues() {
    TypedProxy typed =
        get(factory().typedRequest().getTyped().with("palette", "milestones", "scores"));
    assertEquals(Arrays.asList(Color.RED, Color.BLUE), typed.getPalette());
    assertEquals(2, typed.getMilestones().size());
    assertEquals(1_600_000_000_000L, typed.getMilestones().get(0).getTime());
    assertEquals(1_650_000_000_000L, typed.getMilestones().get(1).getTime());
    assertEquals(Integer.valueOf(10), typed.getScores().get("alpha"));
    assertEquals(Integer.valueOf(20), typed.getScores().get("beta"));
  }

  @Test
  public void persistsEnumAndDateLists() {
    TypedProxy typed = get(factory().typedRequest().getTyped().with("palette", "milestones"));
    TypedRequestFactory.TypedRequest context = factory().typedRequest();
    TypedProxy edited = context.edit(typed);
    edited.setPalette(Arrays.asList(Color.GREEN, Color.RED));
    edited.setMilestones(Arrays.asList(new Date(1_234_567_890_000L)));

    get(factory().typedRequest().persist(edited));

    TypedProxy reloaded = get(factory().typedRequest().getTyped().with("palette", "milestones"));
    assertEquals(Arrays.asList(Color.GREEN, Color.RED), reloaded.getPalette());
    assertEquals(1, reloaded.getMilestones().size());
    assertEquals(1_234_567_890_000L, reloaded.getMilestones().get(0).getTime());

    get(factory().typedRequest().reset());
  }

  @Test
  public void reportsInvocationFailure() {
    boolean[] success = new boolean[1];
    ServerFailure[] failure = new ServerFailure[1];
    factory()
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
  public void reportsConstraintViolations() {
    TypedProxy typed = get(factory().typedRequest().getTyped());
    TypedProxy edited = factory().typedRequest().edit(typed);
    edited.setName("");

    Set<ConstraintViolation<?>> violations = new LinkedHashSet<>();
    Throwable[] failure = new Throwable[1];
    factory()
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

    // Validation happens after edited properties are applied, so put the
    // fixture back into a valid state for the remaining browser tests.
    get(factory().typedRequest().reset());
  }

  @Test
  public void fetchesMapOfEntityProxies() {
    TypedProxy typed = get(factory().typedRequest().getTyped().with("animals", "animals.values"));
    assertEquals(2, typed.getAnimals().size());

    AnimalProxy dog = typed.getAnimals().get("dog");
    assertTrue(dog instanceof DogProxy);
    assertEquals("Rex", dog.getName());
    assertEquals(3, ((DogProxy) dog).getBarks());

    AnimalProxy cat = typed.getAnimals().get("cat");
    assertTrue(cat instanceof CatProxy);
    assertEquals("Mog", cat.getName());
    assertTrue(((CatProxy) cat).isIndoor());
  }

  @Test
  public void persistsMapOfEntityProxies() {
    TypedProxy typed = get(factory().typedRequest().getTyped().with("animals", "animals.values"));
    TypedRequestFactory.TypedRequest context = factory().typedRequest();
    TypedProxy edited = context.edit(typed);
    DogProxy dog = context.edit((DogProxy) typed.getAnimals().get("dog"));
    dog.setBarks(9);

    Map<String, AnimalProxy> animals = new LinkedHashMap<>(edited.getAnimals());
    animals.put("dog", dog);
    edited.setAnimals(animals);

    get(factory().typedRequest().persist(edited));

    TypedProxy reloaded =
        get(factory().typedRequest().getTyped().with("animals", "animals.values"));
    assertEquals(9, ((DogProxy) reloaded.getAnimals().get("dog")).getBarks());

    get(factory().typedRequest().reset());
  }

  @Test
  public void fetchesPolymorphicAnimalList() {
    List<AnimalProxy> animals = get(factory().typedRequest().getAnimals());
    assertEquals(2, animals.size());

    AnimalProxy first = animals.get(0);
    assertTrue(first instanceof DogProxy);
    DogProxy dog = (DogProxy) first;
    assertEquals("Rex", dog.getName());
    assertEquals(3, dog.getBarks());

    AnimalProxy second = animals.get(1);
    assertTrue(second instanceof CatProxy);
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
