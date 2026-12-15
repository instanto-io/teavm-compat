package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.dynatablerf.shared.AddressProxy;
import com.instanto.requestfactory.editor.fixture.StringEditor;

/** Mirrors the GWT dynatablerf {@code AddressEditor}. */
public final class DynaAddressEditor implements Editor<AddressProxy> {
  public final LeafValueEditor<String> street = new StringEditor();
  public final LeafValueEditor<String> city = new StringEditor();
  public final LeafValueEditor<String> state = new StringEditor();
  public final LeafValueEditor<String> zip = new StringEditor();
}
