package com.instanto.requestfactory.editor.fixture;

import com.google.web.bindery.requestfactory.shared.ValueProxy;

public interface AddressProxy extends ValueProxy {
  String getCity();

  void setCity(String city);
}
