package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import elemental2.dom.HTMLElement;

/** Plain DOM person editor mirroring the dynatablerf {@code PersonEditor}. */
public final class DynaDemoPersonEditor implements Editor<PersonProxy> {
  public final LeafValueEditor<String> name;
  public final LeafValueEditor<String> description;
  public final LeafValueEditor<String> note;
  public final DynaDemoAddressEditor address;
  public final MentorSelector mentor;
  public final DynaDemoScheduleEditor classSchedule;

  public DynaDemoPersonEditor(HTMLElement parent, DynaTableRequestFactory factory) {
    name = new DomTextEditor(parent, "Name");
    description = new DomTextEditor(parent, "Description");
    note = new DomTextEditor(parent, "Note");
    address = new DynaDemoAddressEditor(parent);
    mentor = new MentorSelector(parent, factory);
    classSchedule = new DynaDemoScheduleEditor(parent);
  }
}
