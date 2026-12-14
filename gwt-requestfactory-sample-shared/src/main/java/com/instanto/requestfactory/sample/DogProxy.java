package com.instanto.requestfactory.sample;

import com.google.web.bindery.requestfactory.shared.ProxyForName;

@ProxyForName("com.instanto.requestfactory.sample.domain.Dog")
public interface DogProxy extends AnimalProxy {

  int getBarks();

  void setBarks(int barks);
}
