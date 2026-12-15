package io.instanto.requestfactory.demo;

import com.google.gwt.core.client.GWT;
import com.google.gwt.sample.expenses.shared.EmployeeProxy;
import com.google.gwt.sample.expenses.shared.ExpenseProxy;
import com.google.gwt.sample.expenses.shared.ExpenseRequest;
import com.google.gwt.sample.expenses.shared.ExpensesRequestFactory;
import com.google.gwt.sample.expenses.shared.ReportProxy;
import com.google.gwt.sample.expenses.shared.ReportRequest;
import com.google.web.bindery.requestfactory.gwt.client.DefaultRequestTransport;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import elemental2.dom.Document;
import elemental2.dom.DomGlobal;
import elemental2.dom.EventListener;
import elemental2.dom.HTMLElement;
import elemental2.dom.HTMLInputElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.validation.ConstraintViolation;

/**
 * A TeaVM expense submission and approval app using the GWT Expenses RequestFactory contracts.
 *
 * <p>Reports move through Draft → Submitted → Approved / Rejected → Paid. Reporters create drafts,
 * edit them and add line items; approvers approve or reject submitted reports; finance marks
 * approved reports reimbursed.
 */
public final class ExpensesDemo {

  private enum Role {
    REPORTER,
    APPROVER
  }

  private static ExpensesRequestFactory factory;
  private static HTMLElement output;
  private static HTMLElement reportList;
  private static HTMLElement reportCard;
  private static HTMLElement reportActions;
  private static HTMLElement reportError;
  private static HTMLElement editForm;
  private static HTMLElement expenseList;
  private static HTMLElement expenseForm;
  private static HTMLElement expenseError;
  private static HTMLElement roleReporter;
  private static HTMLElement roleApprover;
  private static HTMLElement newReportButton;

  private static ReportEditor reportEditor;
  private static ReportEditorDriver editorDriver;
  private static RequestContext editContext;

  private static List<EmployeeProxy> employees = new ArrayList<>();
  private static List<ReportProxy> reports = new ArrayList<>();
  private static List<ExpenseProxy> expenses = new ArrayList<>();
  private static ReportProxy selected;
  private static Role role = Role.REPORTER;
  private static boolean selectNewest;
  private static boolean editAfterLoad;
  private static int requestId;

  private ExpensesDemo() {}

  public static void main(String[] args) {
    Document document = DomGlobal.document;
    output = (HTMLElement) document.getElementById("output");
    reportList = (HTMLElement) document.getElementById("report-list");
    reportCard = (HTMLElement) document.getElementById("report-card");
    reportActions = (HTMLElement) document.getElementById("report-actions");
    reportError = (HTMLElement) document.getElementById("report-error");
    editForm = (HTMLElement) document.getElementById("edit-form");
    expenseList = (HTMLElement) document.getElementById("expense-list");
    expenseForm = (HTMLElement) document.getElementById("expense-form");
    expenseError = (HTMLElement) document.getElementById("expense-error");
    roleReporter = (HTMLElement) document.getElementById("role-reporter");
    roleApprover = (HTMLElement) document.getElementById("role-approver");
    newReportButton = (HTMLElement) document.getElementById("new-report");

    factory = GWT.create(ExpensesRequestFactory.class);
    DefaultRequestTransport transport = new DefaultRequestTransport();
    transport.setRequestUrl("/app/gwtRequest");
    factory.initialize(null, transport);

    HTMLElement editorPanel = (HTMLElement) document.getElementById("editor");
    reportEditor = new ReportEditor(editorPanel);
    editorDriver = GWT.create(ReportEditorDriver.class);
    editorDriver.initialize(factory, reportEditor);

    roleReporter.addEventListener("click", event -> setRole(Role.REPORTER));
    roleApprover.addEventListener("click", event -> setRole(Role.APPROVER));
    click("reload", event -> loadReports());
    click("new-report", event -> newReport());
    click("add-expense", event -> showExpenseForm());
    click("save-expense", event -> saveExpense());
    click("cancel-expense", event -> hideExpenseForm());

    addButton(
        (HTMLElement) document.getElementById("editor-controls"),
        "Save report",
        "primary",
        event -> saveReport());
    addButton(
        (HTMLElement) document.getElementById("editor-controls"),
        "Cancel",
        "soft",
        event -> cancelEdit());

    updateRoleButtons();
    bootstrap();
  }

  // ------------------------------------------------------------------
  // Loading
  // ------------------------------------------------------------------

  private static void bootstrap() {
    final int id = begin("Loading employees...");
    factory
        .employeeRequest()
        .findAllEmployees()
        .fire(
            new Receiver<List<EmployeeProxy>>() {
              @Override
              public void onSuccess(List<EmployeeProxy> loaded) {
                if (stale(id)) {
                  return;
                }
                employees = loaded;
                reportEditor.setEmployees(loaded);
                loadReports();
              }

              @Override
              public void onFailure(ServerFailure error) {
                if (!stale(id)) {
                  failure("employees", error);
                }
              }
            });
  }

  private static void loadReports() {
    final Long previous = selected == null ? null : selected.getId();
    final int id = begin("Loading reports...");
    factory
        .reportRequest()
        .findAllReports()
        .with("reporter", "approvedSupervisor")
        .fire(
            new Receiver<List<ReportProxy>>() {
              @Override
              public void onSuccess(List<ReportProxy> loaded) {
                if (stale(id)) {
                  return;
                }
                reports = loaded;
                ReportProxy next;
                if (selectNewest) {
                  selectNewest = false;
                  next = newest(loaded);
                } else {
                  next = find(loaded, previous);
                }
                if (next == null) {
                  next = firstVisible(loaded);
                }
                selectReport(next, false);
                if (editAfterLoad && next != null) {
                  editAfterLoad = false;
                  editReport();
                }
                output.textContent = "Reports (" + loaded.size() + ") @ " + new java.util.Date();
              }

              @Override
              public void onFailure(ServerFailure error) {
                if (!stale(id)) {
                  failure("reports", error);
                }
              }
            });
  }

  private static void loadExpenses(ReportProxy report) {
    if (report == null || report.getId() == null) {
      expenses = new ArrayList<>();
      renderExpenses();
      return;
    }
    final int id = begin("Loading expenses for \"" + report.getPurpose() + "\"...");
    factory
        .expenseRequest()
        .findExpensesByReport(report.getId())
        .fire(
            new Receiver<List<ExpenseProxy>>() {
              @Override
              public void onSuccess(List<ExpenseProxy> loaded) {
                if (stale(id)) {
                  return;
                }
                expenses = loaded;
                renderExpenses();
                renderReportCard();
              }

              @Override
              public void onFailure(ServerFailure error) {
                if (!stale(id)) {
                  failure("expenses", error);
                }
              }
            });
  }

  // ------------------------------------------------------------------
  // Selection and rendering
  // ------------------------------------------------------------------

  private static void setRole(Role next) {
    role = next;
    updateRoleButtons();
    selected = null;
    expenses = new ArrayList<>();
    editContext = null;
    editForm.className = "edit-mode is-hidden";
    reportCard.className = "card empty";
    reportCard.textContent = "Select a report.";
    reportActions.textContent = "";
    clearReportError();
    hideExpenseForm();
    renderExpenses();
    loadReports();
  }

  private static void selectReport(ReportProxy report, boolean guard) {
    if (guard
        && editContext != null
        && report != selected
        && editorDriver.isDirty()
        && !DomGlobal.confirm("Discard unsaved changes?")) {
      renderReports();
      return;
    }
    selected = report;
    editContext = null;
    editForm.className = "edit-mode is-hidden";
    clearReportError();
    renderReports();
    renderReportCard();
    renderReportActions();
    renderExpenses();
    if (report == null) {
      expenses = new ArrayList<>();
      renderExpenses();
    } else {
      loadExpenses(report);
    }
    hideExpenseForm();
  }

  private static void renderReports() {
    reportList.textContent = "";
    boolean any = false;
    int selectedId =
        selected == null || selected.getId() == null ? -1 : selected.getId().intValue();
    for (ReportProxy report : reports) {
      if (!visible(report)) {
        continue;
      }
      any = true;
      int id = report.getId() == null ? -1 : report.getId().intValue();
      HTMLElement row = el("button", "result" + (id == selectedId ? " selected" : ""), null);
      row.appendChild(el("span", "id", "#" + id));
      HTMLElement main = el("div", "main", null);
      main.appendChild(el("div", "title", report.getPurpose()));
      main.appendChild(
          el("div", "sub", nameOf(report.getReporter()) + " \u00b7 " + report.getDepartment()));
      row.appendChild(main);
      HTMLElement right = el("div", "result-right", null);
      right.appendChild(el("span", "amount", money(report.getTotal())));
      right.appendChild(
          el("span", "status " + statusClass(report.getStatus()), report.getStatus()));
      row.appendChild(right);
      row.addEventListener("click", event -> selectReport(report, true));
      reportList.appendChild(row);
    }
    if (!any) {
      reportList.appendChild(
          el(
              "div",
              "empty",
              role == Role.APPROVER
                  ? "No reports are awaiting your approval."
                  : "No reports yet. Create one to get started."));
    }
  }

  private static void renderReportCard() {
    if (selected == null) {
      reportCard.className = "card empty";
      reportCard.textContent = "Select a report.";
      return;
    }
    reportCard.className = "card";
    reportCard.textContent = "";

    HTMLElement head = el("div", "card-head", null);
    HTMLElement identity = el("div", null, null);
    identity.appendChild(el("div", "card-name", selected.getPurpose()));
    identity.appendChild(
        el("div", "card-sub", selected.getDepartment() + " \u00b7 " + date(selected.getCreated())));
    head.appendChild(identity);
    head.appendChild(
        el("span", "status " + statusClass(selected.getStatus()), selected.getStatus()));
    reportCard.appendChild(head);

    HTMLElement facts = el("dl", "card-facts", null);
    addFact(facts, "Reporter", nameOf(selected.getReporter()));
    addFact(facts, "Approved by", nameOf(selected.getApprovedSupervisor()));
    addFact(facts, "Total", money(selected.getTotal()));
    addFact(facts, "Notes", emptyToDash(selected.getNotes()));
    if (selected.getDecisionNotes() != null && !selected.getDecisionNotes().isEmpty()) {
      addFact(facts, "Decision", selected.getDecisionNotes());
    }
    reportCard.appendChild(facts);
  }

  private static void renderReportActions() {
    reportActions.textContent = "";
    if (selected == null) {
      return;
    }
    String status = selected.getStatus();
    if (role == Role.REPORTER) {
      if (editable(selected)) {
        addAction("Edit report", "primary", event -> editReport());
        addAction("Submit for approval", "soft", event -> submitReport());
        addAction("Delete", "danger", event -> deleteReport());
      } else if ("SUBMITTED".equals(status)) {
        reportActions.appendChild(
            el("span", "muted", "Awaiting approval \u2014 switch to Approver to review."));
      } else if ("APPROVED".equals(status)) {
        addAction("Mark reimbursed", "primary", event -> reimburseReport());
      } else if ("PAID".equals(status)) {
        reportActions.appendChild(el("span", "muted", "Reimbursed."));
      }
    } else {
      if ("SUBMITTED".equals(status)) {
        addAction("Approve", "primary", event -> approveReport());
        addAction("Reject\u2026", "danger", event -> rejectReport());
      } else {
        reportActions.appendChild(el("span", "muted", "This report is not awaiting approval."));
      }
    }
  }

  private static void renderExpenses() {
    expenseList.textContent = "";
    if (expenses.isEmpty()) {
      expenseList.appendChild(el("div", "empty", "No expenses on this report."));
    } else {
      for (ExpenseProxy expense : expenses) {
        HTMLElement row = el("div", "result", null);
        row.appendChild(el("span", "id", "#" + expense.getId()));
        HTMLElement main = el("div", "main", null);
        main.appendChild(
            el("div", "title", expense.getCategory() + " \u00b7 " + money(expense.getAmount())));
        String sub = expense.getDescription();
        if (expense.getReasonDenied() != null && !expense.getReasonDenied().isEmpty()) {
          sub = sub + " \u2014 " + expense.getReasonDenied();
        }
        main.appendChild(el("div", "sub", sub));
        row.appendChild(main);
        HTMLElement right = el("div", "result-right", null);
        right.appendChild(
            el(
                "span",
                "status " + approvalClass(expense.getApproval()),
                expense.getApproval() == null ? "PENDING" : expense.getApproval()));
        if (canEditExpenses()) {
          HTMLElement remove = el("button", "danger small", "Remove");
          remove.addEventListener("click", event -> removeExpense(expense));
          right.appendChild(remove);
        }
        row.appendChild(right);
        expenseList.appendChild(row);
      }
    }
    HTMLElement add = (HTMLElement) DomGlobal.document.getElementById("add-expense");
    add.className = canEditExpenses() ? "primary" : "primary is-hidden";
  }

  private static void addFact(HTMLElement facts, String term, String value) {
    HTMLElement wrap = el("div", null, null);
    wrap.appendChild(el("dt", null, term));
    wrap.appendChild(el("dd", null, value));
    facts.appendChild(wrap);
  }

  // ------------------------------------------------------------------
  // Report editor
  // ------------------------------------------------------------------

  private static void newReport() {
    if (role != Role.REPORTER) {
      return;
    }
    status("Creating draft report...");
    ReportRequest context = factory.reportRequest();
    ReportProxy created = context.create(ReportProxy.class);
    created.setPurpose("New expense report");
    created.setDepartment("Engineering");
    created.setNotes("");
    created.setCreated(new java.util.Date());
    created.setReporter(preferredEmployee());
    created.setApprovedSupervisor(preferredEmployee());
    context
        .persist()
        .using(created)
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                selectNewest = true;
                editAfterLoad = true;
                loadReports();
              }

              @Override
              public void onFailure(ServerFailure error) {
                showReportError("Could not create report: " + error.getMessage());
              }
            });
  }

  private static void editReport() {
    if (selected == null || !editable(selected)) {
      return;
    }
    ReportRequest context = factory.reportRequest();
    editorDriver.edit(selected, context);
    context.persist().using(selected);
    editContext = context;
    reportCard.className = "card is-hidden";
    editForm.className = "edit-mode";
    reportActions.textContent = "";
    clearReportError();
    status("Editing \"" + selected.getPurpose() + "\".");
  }

  private static void saveReport() {
    if (editContext == null) {
      return;
    }
    RequestContext context = editorDriver.flush();
    if (editorDriver.hasErrors()) {
      showReportError("Fix " + editorDriver.getErrors().size() + " field(s) before saving.");
      return;
    }
    status("Saving report...");
    context.fire(
        new Receiver<Void>() {
          @Override
          public void onSuccess(Void response) {
            hideEditForm();
            loadReports();
          }

          @Override
          public void onConstraintViolation(Set<ConstraintViolation<?>> violations) {
            editorDriver.setConstraintViolations(violations);
            showReportError("The server rejected this report: " + firstMessage(editorDriver));
          }

          @Override
          public void onFailure(ServerFailure error) {
            showReportError("Could not save report: " + error.getMessage());
          }
        });
  }

  private static void cancelEdit() {
    if (editContext == null) {
      return;
    }
    if (editorDriver.isDirty() && !DomGlobal.confirm("Discard unsaved changes?")) {
      return;
    }
    hideEditForm();
    status("Edit cancelled.");
  }

  private static void hideEditForm() {
    editContext = null;
    editForm.className = "edit-mode is-hidden";
    reportCard.className = "card";
    renderReportCard();
    renderReportActions();
  }

  // ------------------------------------------------------------------
  // Workflow actions
  // ------------------------------------------------------------------

  private static void submitReport() {
    if (selected == null) {
      return;
    }
    status("Submitting report for approval...");
    factory.reportRequest().submit().using(selected).fire(actionReceiver("submit"));
  }

  private static void approveReport() {
    if (selected == null) {
      return;
    }
    status("Approving report...");
    factory.reportRequest().approve().using(selected).fire(actionReceiver("approve"));
  }

  private static void rejectReport() {
    if (selected == null) {
      return;
    }
    String reason = DomGlobal.prompt("Why is this report being rejected?", "");
    if (reason == null) {
      return;
    }
    if (reason.trim().isEmpty()) {
      showReportError("A rejection reason is required.");
      return;
    }
    status("Rejecting report...");
    factory.reportRequest().reject(reason.trim()).using(selected).fire(actionReceiver("reject"));
  }

  private static void reimburseReport() {
    if (selected == null) {
      return;
    }
    status("Marking report reimbursed...");
    factory.reportRequest().reimburse().using(selected).fire(actionReceiver("reimburse"));
  }

  private static void deleteReport() {
    if (selected == null) {
      return;
    }
    if (!DomGlobal.confirm("Delete report \"" + selected.getPurpose() + "\"?")) {
      return;
    }
    status("Deleting report...");
    factory
        .reportRequest()
        .remove()
        .using(selected)
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                selected = null;
                loadReports();
              }

              @Override
              public void onFailure(ServerFailure error) {
                showReportError("Could not delete report: " + error.getMessage());
              }
            });
  }

  private static Receiver<Void> actionReceiver(String action) {
    return new Receiver<Void>() {
      @Override
      public void onSuccess(Void response) {
        loadReports();
      }

      @Override
      public void onFailure(ServerFailure error) {
        showReportError("Could not " + action + " the report: " + error.getMessage());
      }
    };
  }

  // ------------------------------------------------------------------
  // Expense line items
  // ------------------------------------------------------------------

  private static void showExpenseForm() {
    if (!canEditExpenses()) {
      return;
    }
    input("expense-category").value = "";
    input("expense-description").value = "";
    input("expense-amount").value = "";
    expenseError.className = "error is-hidden";
    expenseForm.className = "expense-form";
  }

  private static void hideExpenseForm() {
    expenseForm.className = "expense-form is-hidden";
  }

  private static void saveExpense() {
    if (!canEditExpenses()) {
      return;
    }
    String category = input("expense-category").value.trim();
    String description = input("expense-description").value.trim();
    String amountText = input("expense-amount").value.trim();
    if (category.isEmpty()) {
      showExpenseError("A category is required.");
      return;
    }
    double amount;
    try {
      amount = Double.parseDouble(amountText);
    } catch (NumberFormatException e) {
      showExpenseError("Enter a valid amount.");
      return;
    }
    if (amount <= 0) {
      showExpenseError("The amount must be greater than zero.");
      return;
    }

    status("Adding expense...");
    ExpenseRequest context = factory.expenseRequest();
    ExpenseProxy expense = context.create(ExpenseProxy.class);
    expense.setCategory(category);
    expense.setDescription(description);
    expense.setAmount(amount);
    expense.setCreated(new java.util.Date());
    expense.setApproval("PENDING");
    expense.setReport(selected);
    context
        .persist()
        .using(expense)
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                hideExpenseForm();
                loadReports();
              }

              @Override
              public void onFailure(ServerFailure error) {
                showExpenseError("Could not add expense: " + error.getMessage());
              }
            });
  }

  private static void removeExpense(ExpenseProxy expense) {
    if (!canEditExpenses()) {
      return;
    }
    if (!DomGlobal.confirm("Remove \"" + expense.getCategory() + "\"?")) {
      return;
    }
    status("Removing expense...");
    factory
        .expenseRequest()
        .remove()
        .using(expense)
        .fire(
            new Receiver<Void>() {
              @Override
              public void onSuccess(Void response) {
                loadReports();
              }

              @Override
              public void onFailure(ServerFailure error) {
                showReportError("Could not remove expense: " + error.getMessage());
              }
            });
  }

  private static boolean canEditExpenses() {
    return role == Role.REPORTER && selected != null && editable(selected);
  }

  // ------------------------------------------------------------------
  // State helpers
  // ------------------------------------------------------------------

  private static boolean editable(ReportProxy report) {
    String status = report.getStatus();
    return "DRAFT".equals(status) || "REJECTED".equals(status);
  }

  private static void updateRoleButtons() {
    roleReporter.className = role == Role.REPORTER ? "role active" : "role";
    roleApprover.className = role == Role.APPROVER ? "role active" : "role";
    newReportButton.style.display = role == Role.REPORTER ? "" : "none";
  }

  private static boolean visible(ReportProxy report) {
    if (role == Role.APPROVER) {
      return "SUBMITTED".equals(report.getStatus());
    }
    return true;
  }

  private static ReportProxy find(List<ReportProxy> list, Long id) {
    if (id == null) {
      return null;
    }
    for (ReportProxy report : list) {
      if (id.equals(report.getId())) {
        return report;
      }
    }
    return null;
  }

  private static ReportProxy newest(List<ReportProxy> list) {
    ReportProxy result = null;
    for (ReportProxy report : list) {
      if (report.getId() == null) {
        continue;
      }
      if (result == null || report.getId() > result.getId()) {
        result = report;
      }
    }
    return result;
  }

  private static ReportProxy firstVisible(List<ReportProxy> list) {
    for (ReportProxy report : list) {
      if (visible(report)) {
        return report;
      }
    }
    return null;
  }

  private static EmployeeProxy preferredEmployee() {
    return employees.isEmpty() ? null : employees.get(0);
  }

  private static void showReportError(String message) {
    reportError.textContent = message;
    reportError.className = "error";
  }

  private static void clearReportError() {
    reportError.textContent = "";
    reportError.className = "error is-hidden";
  }

  private static void showExpenseError(String message) {
    expenseError.textContent = message;
    expenseError.className = "error";
  }

  private static String firstMessage(ReportEditorDriver driver) {
    return driver.getErrors().isEmpty()
        ? "validation failed"
        : driver.getErrors().get(0).getMessage();
  }

  // ------------------------------------------------------------------
  // Formatting and DOM helpers
  // ------------------------------------------------------------------

  private static String statusClass(String status) {
    if ("SUBMITTED".equals(status)) {
      return "status-submitted";
    }
    if ("APPROVED".equals(status)) {
      return "status-approved";
    }
    if ("REJECTED".equals(status)) {
      return "status-rejected";
    }
    if ("PAID".equals(status)) {
      return "status-paid";
    }
    return "status-draft";
  }

  private static String approvalClass(String approval) {
    if ("APPROVED".equals(approval)) {
      return "status-approved";
    }
    if ("DENIED".equals(approval)) {
      return "status-rejected";
    }
    return "status-submitted";
  }

  private static String money(Double value) {
    if (value == null) {
      return "$0.00";
    }
    long cents = Math.round(Math.abs(value) * 100);
    String text = "$" + (cents / 100) + "." + (cents % 100 < 10 ? "0" : "") + (cents % 100);
    return value < 0 ? "-" + text : text;
  }

  private static String date(java.util.Date value) {
    return value == null ? "\u2014" : value.toString();
  }

  private static String nameOf(EmployeeProxy employee) {
    return employee == null ? "\u2014" : employee.getDisplayName();
  }

  private static String emptyToDash(String value) {
    return value == null || value.isEmpty() ? "\u2014" : value;
  }

  private static void addAction(String label, String style, EventListener listener) {
    HTMLElement button = el("button", style, label);
    button.addEventListener("click", listener);
    reportActions.appendChild(button);
  }

  private static void click(String id, EventListener listener) {
    ((HTMLElement) DomGlobal.document.getElementById(id)).addEventListener("click", listener);
  }

  private static HTMLInputElement input(String id) {
    return (HTMLInputElement) DomGlobal.document.getElementById(id);
  }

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
