package com.instanto.requestfactory.sample.domain;

public class Animal {

  private String id;
  private Integer version = 0;
  private String name;

  public static Animal findAnimal(String id) {
    return TypedService.findAnimal(id);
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
}
