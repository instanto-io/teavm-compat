package com.instanto.requestfactory.sample;

import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.ProxyForName;
import java.util.Date;
import java.util.List;
import java.util.Map;

@ProxyForName("com.instanto.requestfactory.sample.domain.TypedEntity")
public interface TypedProxy extends EntityProxy {

  Map<String, String> getLabels();

  void setLabels(Map<String, String> labels);

  Map<String, AnimalProxy> getAnimals();

  void setAnimals(Map<String, AnimalProxy> animals);

  Color getColor();

  void setColor(Color color);

  List<Color> getPalette();

  void setPalette(List<Color> palette);

  List<Date> getMilestones();

  void setMilestones(List<Date> milestones);

  Map<String, Integer> getScores();

  void setScores(Map<String, Integer> scores);

  Date getCreated();

  void setCreated(Date created);

  String getName();

  void setName(String name);
}
