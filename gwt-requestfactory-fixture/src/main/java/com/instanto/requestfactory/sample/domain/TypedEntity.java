package com.instanto.requestfactory.sample.domain;

import com.instanto.requestfactory.sample.Color;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.validation.constraints.NotBlank;

public class TypedEntity {

  private String id;
  private Integer version = 0;
  @NotBlank private String name;
  private Map<String, String> labels = new LinkedHashMap<>();
  private Map<String, Animal> animals = new LinkedHashMap<>();
  private Color color;
  private Date created;
  private List<Color> palette = new ArrayList<>();
  private List<Date> milestones = new ArrayList<>();
  private Map<String, Integer> scores = new LinkedHashMap<>();

  public static TypedEntity findTypedEntity(String id) {
    return TypedService.findTyped(id);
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

  public Map<String, String> getLabels() {
    return labels;
  }

  public void setLabels(Map<String, String> labels) {
    this.labels = labels;
  }

  public Map<String, Animal> getAnimals() {
    return animals;
  }

  public void setAnimals(Map<String, Animal> animals) {
    this.animals = animals;
  }

  public Color getColor() {
    return color;
  }

  public void setColor(Color color) {
    this.color = color;
  }

  public Date getCreated() {
    return created;
  }

  public void setCreated(Date created) {
    this.created = created;
  }

  public List<Color> getPalette() {
    return palette;
  }

  public void setPalette(List<Color> palette) {
    this.palette = palette;
  }

  public List<Date> getMilestones() {
    return milestones;
  }

  public void setMilestones(List<Date> milestones) {
    this.milestones = milestones;
  }

  public Map<String, Integer> getScores() {
    return scores;
  }

  public void setScores(Map<String, Integer> scores) {
    this.scores = scores;
  }
}
