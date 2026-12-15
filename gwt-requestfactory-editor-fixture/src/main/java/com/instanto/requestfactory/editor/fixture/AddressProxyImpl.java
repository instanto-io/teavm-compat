package com.instanto.requestfactory.editor.fixture;

public final class AddressProxyImpl implements AddressProxy {
  private String city;

  @Override
  public String getCity() {
    return city;
  }

  @Override
  public void setCity(String city) {
    this.city = city;
  }
}
