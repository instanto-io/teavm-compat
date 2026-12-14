package com.instanto.requestfactory.editor.fixture;

import com.google.gwt.editor.client.LeafValueEditor;

public final class IntEditor implements LeafValueEditor<Integer> {
  private Integer value;

  @Override
  public void setValue(Integer value) {
    this.value = value;
  }

  @Override
  public Integer getValue() {
    return value;
  }
}
