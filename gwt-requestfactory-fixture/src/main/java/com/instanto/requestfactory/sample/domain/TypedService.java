package com.instanto.requestfactory.sample.domain;

import com.instanto.requestfactory.sample.Color;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Static service behind TypedRequestFactory. */
public final class TypedService {

  private static final Map<String, Animal> ANIMALS = new LinkedHashMap<>();
  private static TypedEntity typed;

  static {
    reset();
  }

  private TypedService() {}

  public static void reset() {
    ANIMALS.clear();

    Dog dog = new Dog();
    dog.setId("dog-1");
    dog.setVersion(1);
    dog.setName("Rex");
    dog.setBarks(3);
    ANIMALS.put(dog.getId(), dog);

    Cat cat = new Cat();
    cat.setId("cat-1");
    cat.setVersion(1);
    cat.setName("Mog");
    cat.setIndoor(true);
    ANIMALS.put(cat.getId(), cat);

    typed = new TypedEntity();
    typed.setId("typed-1");
    typed.setVersion(1);
    typed.setName("Typed");
    Map<String, String> labels = new LinkedHashMap<>();
    labels.put("kind", "sample");
    labels.put("owner", "instanto");
    typed.setLabels(labels);
    Map<String, Animal> animals = new LinkedHashMap<>();
    animals.put("dog", dog);
    animals.put("cat", cat);
    typed.setAnimals(animals);
    typed.setColor(Color.BLUE);
    typed.setCreated(new Date(1_700_000_000_000L));

    List<Color> palette = new ArrayList<>();
    palette.add(Color.RED);
    palette.add(Color.BLUE);
    typed.setPalette(palette);

    List<Date> milestones = new ArrayList<>();
    milestones.add(new Date(1_600_000_000_000L));
    milestones.add(new Date(1_650_000_000_000L));
    typed.setMilestones(milestones);

    Map<String, Integer> scores = new LinkedHashMap<>();
    scores.put("alpha", 10);
    scores.put("beta", 20);
    typed.setScores(scores);
  }

  public static TypedEntity getTyped() {
    return typed;
  }

  public static void persist(TypedEntity entity) {
    typed = entity;
  }

  public static void fail(String message) {
    throw new IllegalStateException(message);
  }

  public static List<Animal> getAnimals() {
    return new ArrayList<>(ANIMALS.values());
  }

  public static Animal findAnimal(String id) {
    return ANIMALS.get(id);
  }

  public static TypedEntity findTyped(String id) {
    return typed != null && typed.getId().equals(id) ? typed : null;
  }
}
