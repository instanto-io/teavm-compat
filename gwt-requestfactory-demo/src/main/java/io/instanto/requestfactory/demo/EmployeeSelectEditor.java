package io.instanto.requestfactory.demo;

import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.expenses.shared.EmployeeProxy;
import elemental2.dom.Document;
import elemental2.dom.DomGlobal;
import elemental2.dom.HTMLElement;
import elemental2.dom.HTMLOptionElement;
import elemental2.dom.HTMLSelectElement;
import java.util.ArrayList;
import java.util.List;

/** A {@code <select>} of employees used as a leaf editor for an employee reference. */
public final class EmployeeSelectEditor implements LeafValueEditor<EmployeeProxy> {

  private final HTMLSelectElement select;
  private List<EmployeeProxy> employees = new ArrayList<>();

  public EmployeeSelectEditor(HTMLElement parent, String labelText) {
    Document document = DomGlobal.document;
    HTMLElement label = (HTMLElement) document.createElement("label");
    label.textContent = labelText + " ";
    select = (HTMLSelectElement) document.createElement("select");
    label.appendChild(select);
    parent.appendChild(label);
  }

  public void setEmployees(List<EmployeeProxy> employees) {
    Long previous = selectedId();
    this.employees = employees;
    select.textContent = "";
    HTMLOptionElement none = (HTMLOptionElement) DomGlobal.document.createElement("option");
    none.value = "";
    none.textContent = "\u2014 none \u2014";
    select.appendChild(none);
    for (EmployeeProxy employee : employees) {
      if (employee.getId() == null) {
        continue;
      }
      HTMLOptionElement option = (HTMLOptionElement) DomGlobal.document.createElement("option");
      option.value = String.valueOf(employee.getId());
      option.textContent = employee.getDisplayName() + " (" + employee.getDepartment() + ")";
      select.appendChild(option);
    }
    select.value = previous == null ? "" : String.valueOf(previous);
  }

  private Long selectedId() {
    String value = select.value;
    if (value == null || value.isEmpty()) {
      return null;
    }
    try {
      return Long.valueOf(value);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  @Override
  public void setValue(EmployeeProxy value) {
    select.value = value == null || value.getId() == null ? "" : String.valueOf(value.getId());
  }

  @Override
  public EmployeeProxy getValue() {
    Long id = selectedId();
    if (id == null) {
      return null;
    }
    for (EmployeeProxy employee : employees) {
      if (id.equals(employee.getId())) {
        return employee;
      }
    }
    return null;
  }
}
