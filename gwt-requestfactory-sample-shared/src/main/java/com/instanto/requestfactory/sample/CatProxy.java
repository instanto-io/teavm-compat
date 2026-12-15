package com.instanto.requestfactory.sample;

import com.google.web.bindery.requestfactory.shared.ProxyForName;

@ProxyForName("com.instanto.requestfactory.sample.domain.Cat")
public interface CatProxy extends AnimalProxy {

  boolean isIndoor();

  void setIndoor(boolean indoor);
}
