package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.core.client.GWT;
import com.google.gwt.sample.dynatablerf.shared.AddressProxy;
import com.google.gwt.sample.dynatablerf.shared.DynaTableRequestFactory;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;
import com.google.gwt.sample.dynatablerf.shared.ScheduleProxy;
import com.google.gwt.sample.dynatablerf.shared.TimeSlotProxy;
import com.google.web.bindery.requestfactory.gwt.client.DefaultRequestTransport;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import elemental2.dom.Document;
import elemental2.dom.DomGlobal;
import elemental2.dom.EventListener;
import elemental2.dom.HTMLElement;
import elemental2.dom.HTMLOptionElement;
import elemental2.dom.HTMLSelectElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.validation.ConstraintViolation;

/**
 * A TeaVM browser application using the GWT dynatablerf interfaces and a generated {@code
 * RequestFactoryEditorDriver}. Shows the person graph with a read-only details card and an editor
 * form.
 */
public final class DynaTableDemo {

  private static final String[] DAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

  private static DynaTableRequestFactory factory;
  private static HTMLElement output;
  private static HTMLElement resultsBox;
  private static HTMLElement detailsCard;
  private static HTMLElement editForm;
  private static HTMLElement editTitle;
  private static HTMLSelectElement personSelect;

  private static final List<PersonProxy> people = new ArrayList<>();
  private static DynaPersonEditorDriver editorDriver;
  private static RequestContext editContext;
  private static int editingIndex = -1;
  private static int requestId;

  private DynaTableDemo() {}

  public static void main(String[] args) {
    Document document = DomGlobal.document;
    output = (HTMLElement) document.getElementById("output");
    resultsBox = (HTMLElement) document.getElementById("results");
    detailsCard = (HTMLElement) document.getElementById("details-card");
    editForm = (HTMLElement) document.getElementById("edit-form");
    editTitle = (HTMLElement) document.getElementById("edit-title");
    personSelect = (HTMLSelectElement) document.getElementById("person-select");

    factory = GWT.create(DynaTableRequestFactory.class);
    DefaultRequestTransport transport = new DefaultRequestTransport();
    transport.setRequestUrl("/app/gwtRequest");
    factory.initialize(null, transport);

    HTMLElement editorPanel = (HTMLElement) document.getElementById("editor");
    DynaDemoPersonEditor editor = new DynaDemoPersonEditor(editorPanel, factory);
    editorDriver = GWT.create(DynaPersonEditorDriver.class);
    editorDriver.initialize(factory, editor);

    HTMLElement load = (HTMLElement) document.getElementById("load-button");
    load.addEventListener("click", event -> loadPeople());
    HTMLElement edit = (HTMLElement) document.getElementById("edit-button");
    edit.addEventListener("click", event -> editSelected());
    personSelect.addEventListener("change", event -> selectIndex(selectedIndex()));

    addButton(
        (HTMLElement) document.getElementById("editor-controls"),
        "Save changes",
        "primary",
        event -> save());
    addButton(
        (HTMLElement) document.getElementById("editor-controls"),
        "Cancel",
        "soft",
        event -> cancel());

    loadPeople();
  }

  // ------------------------------------------------------------------
  // Loading
  // ------------------------------------------------------------------

  private static void loadPeople() {
    final int id = begin("Loading people...");
    factory
        .schoolCalendarRequest()
        .getPeople(0, 20, DynaTableRequestFactory.SchoolCalendarRequest.ALL_DAYS)
        .with(editorDriver.getPaths())
        .fire(
            new Receiver<List<PersonProxy>>() {
              @Override
              public void onSuccess(List<PersonProxy> loaded) {
                if (stale(id)) {
                  return;
                }
                int previous = selectedIndex();
                people.clear();
                people.addAll(loaded);
                int next =
                    previous >= 0 && previous < loaded.size()
                        ? previous
                        : (loaded.isEmpty() ? -1 : 0);
                populate(loaded, next);
                renderResults();
                if (next >= 0) {
                  personSelect.value = String.valueOf(next);
                  renderDetails();
                } else {
                  detailsCard.className = "card empty";
                  detailsCard.textContent = "No people on the server.";
                }
                output.textContent = "People (" + loaded.size() + ") @ " + new java.util.Date();
              }

              @Override
              public void onFailure(ServerFailure error) {
                if (!stale(id)) {
                  failure("people", error);
                }
              }
            });
  }

  private static void populate(List<PersonProxy> loaded, int selectedIndex) {
    while (personSelect.options.length > 0) {
      personSelect.remove(0);
    }
    for (int i = 0; i < loaded.size(); i++) {
      PersonProxy person = loaded.get(i);
      HTMLOptionElement option = (HTMLOptionElement) DomGlobal.document.createElement("option");
      option.value = String.valueOf(i);
      option.textContent =
          "#" + (i + 1) + " " + displayName(person) + " \u2014 " + person.getDescription();
      personSelect.appendChild(option);
    }
  }

  private static void renderResults() {
    resultsBox.textContent = "";
    int selected = selectedIndex();
    for (int i = 0; i < people.size(); i++) {
      final int index = i;
      PersonProxy person = people.get(i);
      HTMLElement row = el("button", "result" + (i == selected ? " selected" : ""), null);
      row.appendChild(el("span", "id", "#" + (i + 1)));
      HTMLElement main = el("div", "main", null);
      main.appendChild(el("div", "title", displayName(person)));
      main.appendChild(el("div", "sub", person.getDescription()));
      row.appendChild(main);
      row.appendChild(el("span", "chip", cityOf(person.getAddress())));
      row.addEventListener("click", event -> selectIndex(index));
      resultsBox.appendChild(row);
    }
  }

  // ------------------------------------------------------------------
  // Details card
  // ------------------------------------------------------------------

  private static void renderDetails() {
    int index = selectedIndex();
    if (index < 0 || index >= people.size()) {
      detailsCard.className = "card empty";
      detailsCard.textContent = "Select a person to see their details.";
      return;
    }
    PersonProxy person = people.get(index);
    detailsCard.className = "card";
    detailsCard.textContent = "";

    HTMLElement head = el("div", "card-head", null);
    HTMLElement identity = el("div", null, null);
    identity.appendChild(el("div", "card-name", displayName(person)));
    identity.appendChild(el("div", "card-sub", person.getDescription()));
    head.appendChild(identity);
    head.appendChild(el("span", "chip", "#" + (index + 1)));
    detailsCard.appendChild(head);

    HTMLElement facts = el("dl", "card-facts", null);
    addFact(facts, "Address", addressText(person.getAddress()));
    addFact(
        facts, "Mentor", person.getMentor() == null ? "\u2014" : displayName(person.getMentor()));
    addFact(facts, "Schedule", scheduleText(person.getClassSchedule()));
    detailsCard.appendChild(facts);
  }

  private static void addFact(HTMLElement facts, String term, String value) {
    HTMLElement wrap = el("div", null, null);
    wrap.appendChild(el("dt", null, term));
    wrap.appendChild(el("dd", null, value == null ? "\u2014" : value));
    facts.appendChild(wrap);
  }

  // ------------------------------------------------------------------
  // Edit form
  // ------------------------------------------------------------------

  private static void editSelected() {
    int index = selectedIndex();
    if (index < 0 || index >= people.size()) {
      status("Load the people list and select a person first.");
      return;
    }
    PersonProxy person = people.get(index);
    DynaTableRequestFactory.PersonRequest context = factory.personRequest();
    editorDriver.edit(person, context);
    context.persist().using(person);
    editContext = context;
    editingIndex = index;
    editTitle.textContent = "#" + (index + 1) + " " + displayName(person);
    detailsCard.className = "card is-hidden";
    editForm.className = "edit-mode";
    status("Editing " + displayName(person) + "; change fields, then Save changes.");
  }

  private static void save() {
    if (editContext == null) {
      status("Select a person and choose Edit first.");
      return;
    }
    RequestContext context = editorDriver.flush();
    if (editorDriver.hasErrors()) {
      output.textContent = "Editor has " + editorDriver.getErrors().size() + " error(s).";
      return;
    }
    exitEditMode();
    status("Saving changes...");
    context.fire(
        new Receiver<Void>() {
          @Override
          public void onSuccess(Void response) {
            loadPeople();
          }

          @Override
          public void onConstraintViolation(Set<ConstraintViolation<?>> violations) {
            editorDriver.setConstraintViolations(violations);
            output.textContent = "Server validation failed; see editor errors.";
          }

          @Override
          public void onFailure(ServerFailure error) {
            failure("save person", error);
          }
        });
  }

  private static void cancel() {
    if (editContext == null) {
      return;
    }
    if (editorDriver.isDirty() && !DomGlobal.confirm("Discard unsaved changes?")) {
      return;
    }
    exitEditMode();
    status("Edit cancelled; showing the stored details.");
  }

  private static void exitEditMode() {
    editContext = null;
    editingIndex = -1;
    editForm.className = "edit-mode is-hidden";
    detailsCard.className = "card";
    renderDetails();
  }

  private static void selectIndex(int index) {
    if (index < 0) {
      renderDetails();
      return;
    }
    if (editingIndex >= 0) {
      if (editingIndex == index) {
        return;
      }
      if (editorDriver.isDirty()
          && !DomGlobal.confirm("Discard unsaved changes and select another person?")) {
        personSelect.value = String.valueOf(editingIndex);
        return;
      }
      exitEditMode();
    }
    personSelect.value = String.valueOf(index);
    renderResults();
    renderDetails();
  }

  private static int selectedIndex() {
    String value = personSelect.value;
    if (value == null || value.isEmpty()) {
      return -1;
    }
    try {
      return Integer.parseInt(value);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  // ------------------------------------------------------------------
  // Formatting
  // ------------------------------------------------------------------

  private static String addressText(AddressProxy address) {
    if (address == null) {
      return "\u2014";
    }
    return address.getStreet()
        + ", "
        + address.getCity()
        + ", "
        + address.getState()
        + " "
        + address.getZip();
  }

  private static String cityOf(AddressProxy address) {
    return address == null || address.getCity() == null ? "?" : address.getCity();
  }

  private static String scheduleText(ScheduleProxy schedule) {
    if (schedule == null || schedule.getTimeSlots() == null || schedule.getTimeSlots().isEmpty()) {
      return "\u2014";
    }
    StringBuilder text = new StringBuilder();
    for (TimeSlotProxy slot : schedule.getTimeSlots()) {
      if (text.length() > 0) {
        text.append(", ");
      }
      text.append(dayName(slot.getDayOfWeek()))
          .append(' ')
          .append(minutes(slot.getStartMinutes()))
          .append("\u2013")
          .append(minutes(slot.getEndMinutes()));
    }
    return text.toString();
  }

  private static String dayName(int day) {
    return day >= 0 && day < DAYS.length ? DAYS[day] : "?";
  }

  private static String minutes(int total) {
    int hour = total / 60;
    int minute = total % 60;
    String suffix = hour < 12 ? "AM" : "PM";
    int display = hour % 12 == 0 ? 12 : hour % 12;
    return display + ":" + (minute < 10 ? "0" + minute : Integer.toString(minute)) + " " + suffix;
  }

  // ------------------------------------------------------------------
  // Helpers
  // ------------------------------------------------------------------

  private static void addButton(
      HTMLElement parent, String label, String style, EventListener listener) {
    HTMLElement button = el("button", style, label);
    button.addEventListener("click", listener);
    parent.appendChild(button);
  }

  private static HTMLElement el(String tag, String className, String text) {
    HTMLElement node = (HTMLElement) DomGlobal.document.createElement(tag);
    if (className != null && !className.isEmpty()) {
      node.className = className;
    }
    if (text != null) {
      node.textContent = text;
    }
    return node;
  }

  private static String displayName(PersonProxy person) {
    String name = person.getName();
    return name == null || name.isEmpty() ? "(no name)" : name;
  }

  private static int begin(String message) {
    int id = ++requestId;
    output.textContent = message + "\n" + new java.util.Date();
    return id;
  }

  private static boolean stale(int id) {
    return id != requestId;
  }

  private static void status(String message) {
    output.textContent = message;
  }

  private static void failure(String operation, ServerFailure error) {
    output.textContent = "Failed to load " + operation + ": " + error.getMessage();
  }
}
