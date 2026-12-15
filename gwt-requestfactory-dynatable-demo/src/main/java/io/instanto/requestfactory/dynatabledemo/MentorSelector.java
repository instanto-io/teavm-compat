package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.IsEditor;
import com.google.gwt.editor.client.adapters.OptionalFieldEditor;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.google.web.bindery.requestfactory.shared.Receiver;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLElement;

/**
 * Mirrors the dynatablerf {@code MentorSelector}: an optional person field exposed through {@link
 * IsEditor} and {@link OptionalFieldEditor}.
 */
public final class MentorSelector
    implements IsEditor<OptionalFieldEditor<PersonProxy, MentorNameEditor>> {

  private final OptionalFieldEditor<PersonProxy, MentorNameEditor> editor;
  private final DynaTableRequestFactory factory;

  public MentorSelector(HTMLElement parent, DynaTableRequestFactory factory) {
    this.factory = factory;
    DomTextEditor nameEditor = new DomTextEditor(parent, "Mentor");
    editor = OptionalFieldEditor.of(new MentorNameEditor(nameEditor));

    HTMLElement row = (HTMLElement) DomGlobal.document.createElement("div");
    row.className = "button-row";
    row.appendChild(button("Choose random", event -> chooseRandom()));
    row.appendChild(button("Clear", event -> editor.setValue(null)));
    parent.appendChild(row);
  }

  @Override
  public OptionalFieldEditor<PersonProxy, MentorNameEditor> asEditor() {
    return editor;
  }

  private void chooseRandom() {
    factory
        .schoolCalendarRequest()
        .getRandomPerson()
        .fire(
            new Receiver<PersonProxy>() {
              @Override
              public void onSuccess(PersonProxy response) {
                editor.setValue(response);
              }
            });
  }

  private static HTMLElement button(String label, elemental2.dom.EventListener listener) {
    HTMLElement button = (HTMLElement) DomGlobal.document.createElement("button");
    button.textContent = label;
    button.addEventListener("click", listener);
    return button;
  }
}
