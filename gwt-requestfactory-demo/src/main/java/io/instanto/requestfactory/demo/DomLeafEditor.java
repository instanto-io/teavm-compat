package io.instanto.requestfactory.demo;

import com.google.gwt.editor.client.LeafValueEditor;
import elemental2.dom.Document;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLElement;
import elemental2.dom.HTMLInputElement;

/** A text input backed by the GWT LeafValueEditor API. */
public final class DomLeafEditor implements LeafValueEditor<String> {

  private final HTMLInputElement input;

  public DomLeafEditor(HTMLElement parent, String labelText) {
    Document document = DomGlobal.document;
    HTMLElement label = (HTMLElement) document.createElement("label");
    label.textContent = labelText + " ";
    input = (HTMLInputElement) document.createElement("input");
    input.type = "text";
    label.appendChild(input);
    parent.appendChild(label);
  }

  @Override
  public void setValue(String value) {
    input.value = value == null ? "" : value;
  }

  @Override
  public String getValue() {
    return input.value;
  }
}
