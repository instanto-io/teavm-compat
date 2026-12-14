package io.instanto.requestfactory.demo;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.LeafValueEditor;
import com.google.gwt.sample.expenses.shared.EmployeeProxy;
import com.google.gwt.sample.expenses.shared.ReportProxy;
import elemental2.dom.HTMLElement;
import java.util.List;

/** Editor for the reporter-authored parts of an expense report. */
public final class ReportEditor implements Editor<ReportProxy> {
  public final LeafValueEditor<String> purpose;
  public final LeafValueEditor<String> department;
  public final LeafValueEditor<String> notes;
  public final EmployeeSelectEditor reporter;
  public final EmployeeSelectEditor approvedSupervisor;

  public ReportEditor(HTMLElement parent) {
    purpose = new DomLeafEditor(parent, "Purpose");
    department = new DomLeafEditor(parent, "Department");
    notes = new DomLeafEditor(parent, "Notes");
    reporter = new EmployeeSelectEditor(parent, "Reporter");
    approvedSupervisor = new EmployeeSelectEditor(parent, "Approved by");
  }

  public void setEmployees(List<EmployeeProxy> employees) {
    reporter.setEmployees(employees);
    approvedSupervisor.setEmployees(employees);
  }
}
