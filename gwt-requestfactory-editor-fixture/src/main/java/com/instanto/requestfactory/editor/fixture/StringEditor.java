package com.instanto.requestfactory.editor.fixture;

import com.google.gwt.editor.client.LeafValueEditor;

public final class StringEditor implements LeafValueEditor<String> {
  private String value;

  @Override
  public void setValue(String value) {
    this.value = value;
  }

  @Override
  public String getValue() {
    return value;
  }
}
