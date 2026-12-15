package com.google.web.bindery.requestfactory.shared;

public enum WriteOperation {
  PERSIST("PERSIST"),
  UPDATE("UPDATE"),
  DELETE("DELETE");

  private final String unObfuscatedEnumName;

  WriteOperation(String unObfuscatedEnumName) {
    this.unObfuscatedEnumName = unObfuscatedEnumName;
  }

  public String getUnObfuscatedEnumName() {
    return unObfuscatedEnumName;
  }
}
