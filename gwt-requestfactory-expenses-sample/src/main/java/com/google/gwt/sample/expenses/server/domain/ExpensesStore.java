package com.google.gwt.sample.expenses.server.domain;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** In-memory backing store for the simplified Expenses sample. */
public final class ExpensesStore {

  static final Map<Long, Employee> EMPLOYEES = new LinkedHashMap<>();
  static final Map<Long, Report> REPORTS = new LinkedHashMap<>();
  static final Map<Long, Expense> EXPENSES = new LinkedHashMap<>();

  private static long nextEmployeeId;
  private static long nextReportId;
  private static long nextExpenseId;

  static {
    reset();
  }

  private ExpensesStore() {}

  public static void reset() {
    EMPLOYEES.clear();
    REPORTS.clear();
    EXPENSES.clear();
    nextEmployeeId = 0;
    nextReportId = 0;
    nextExpenseId = 0;

    Employee ada = new Employee();
    ada.setUserName("ada");
    ada.setDepartment("Engineering");
    ada.setDisplayName("Ada Lovelace");
    ada.setPassword("password");
    save(ada);

    Employee grace = new Employee();
    grace.setUserName("grace");
    grace.setDepartment("Engineering");
    grace.setDisplayName("Grace Hopper");
    grace.setPassword("password");
    grace.setSupervisor(ada);
    save(grace);

    Employee alan = new Employee();
    alan.setUserName("alan");
    alan.setDepartment("Research");
    alan.setDisplayName("Alan Turing");
    alan.setPassword("password");
    save(alan);

    Report report = new Report();
    report.setCreated(new Date(1_700_000_000_000L));
    report.setDepartment("Engineering");
    report.setPurpose("Conference");
    report.setNotes("Attend the compiler conference");
    report.setReporter(grace);
    report.setApprovedSupervisor(ada);
    report.setStatus("DRAFT");
    save(report);

    Expense expense = new Expense();
    expense.setCreated(new Date(1_700_000_100_000L));
    expense.setAmount(125.50);
    expense.setCategory("Travel");
    expense.setDescription("Rail ticket");
    expense.setApproval("PENDING");
    expense.setReport(report);
    save(expense);

    Expense lunch = new Expense();
    lunch.setCreated(new Date(1_700_000_200_000L));
    lunch.setAmount(18.75);
    lunch.setCategory("Meals");
    lunch.setDescription("Lunch");
    lunch.setApproval("PENDING");
    lunch.setReport(report);
    save(lunch);
  }

  static Employee save(Employee employee) {
    if (employee.getId() == null) {
      employee.setId(++nextEmployeeId);
    } else if (employee.getId() > nextEmployeeId) {
      nextEmployeeId = employee.getId();
    }
    employee.setVersion(employee.getVersion() == null ? 1 : employee.getVersion() + 1);
    EMPLOYEES.put(employee.getId(), employee);
    return employee;
  }

  static void remove(Employee employee) {
    EMPLOYEES.remove(employee.getId());
  }

  static Report save(Report report) {
    if (report.getId() == null) {
      report.setId(++nextReportId);
    } else if (report.getId() > nextReportId) {
      nextReportId = report.getId();
    }
    report.setVersion(report.getVersion() == null ? 1 : report.getVersion() + 1);
    REPORTS.put(report.getId(), report);
    return report;
  }

  static void remove(Report report) {
    REPORTS.remove(report.getId());
  }

  static Expense save(Expense expense) {
    if (expense.getId() == null) {
      expense.setId(++nextExpenseId);
    } else if (expense.getId() > nextExpenseId) {
      nextExpenseId = expense.getId();
    }
    expense.setVersion(expense.getVersion() == null ? 1 : expense.getVersion() + 1);
    EXPENSES.put(expense.getId(), expense);
    return expense;
  }

  static void remove(Expense expense) {
    EXPENSES.remove(expense.getId());
  }

  static List<Employee> employees() {
    return new ArrayList<>(EMPLOYEES.values());
  }

  static List<Report> reports() {
    return new ArrayList<>(REPORTS.values());
  }

  static List<Expense> expenses() {
    return new ArrayList<>(EXPENSES.values());
  }
}
