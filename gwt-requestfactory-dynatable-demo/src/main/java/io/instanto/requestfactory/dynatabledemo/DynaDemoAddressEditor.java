package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.dynatablerf.shared.AddressProxy;
import elemental2.dom.HTMLElement;

/** Plain DOM address editor. */
public final class DynaDemoAddressEditor implements Editor<AddressProxy> {
  public final LeafValueEditor<String> street;
  public final LeafValueEditor<String> city;
  public final LeafValueEditor<String> state;
  public final LeafValueEditor<String> zip;

  public DynaDemoAddressEditor(HTMLElement parent) {
    street = new DomTextEditor(parent, "Street");
    city = new DomTextEditor(parent, "City");
    state = new DomTextEditor(parent, "State");
    zip = new DomTextEditor(parent, "Zip");
  }
}
