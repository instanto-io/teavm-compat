package com.instanto.requestfactory.sample;

import com.google.web.bindery.requestfactory.shared.EntityProxy;
import com.google.web.bindery.requestfactory.shared.ProxyForName;

@ProxyForName("com.instanto.requestfactory.sample.domain.Animal")
public interface AnimalProxy extends EntityProxy {

  String getName();

  void setName(String name);
}
