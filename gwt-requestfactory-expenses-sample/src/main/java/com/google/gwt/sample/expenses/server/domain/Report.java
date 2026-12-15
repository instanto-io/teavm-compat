package com.google.gwt.sample.expenses.server.domain;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Simplified server-side Report for the vendored Expenses sample. */
public class Report {

  public static long countReports() {
    return ExpensesStore.REPORTS.size();
  }

  public static long countReportsBySearch(Long employeeId, String department, String startsWith) {
    return search(employeeId, department, startsWith).size();
  }

  public static List<Report> findAllReports() {
    return ExpensesStore.reports();
  }

  public static Report findReport(Long id) {
    return id == null ? null : ExpensesStore.REPORTS.get(id);
  }

  public static List<Report> findReportEntries(int firstResult, int maxResults) {
    return slice(ExpensesStore.reports(), firstResult, maxResults);
  }

  public static List<Report> findReportEntriesBySearch(
      Long employeeId,
      String department,
      String startsWith,
      String orderBy,
      int firstResult,
      int maxResults) {
    return slice(search(employeeId, department, startsWith), firstResult, maxResults);
  }

  public static List<Report> findReportsByEmployee(Long employeeId) {
    return search(employeeId, null, null);
  }

  private static List<Report> search(Long employeeId, String department, String startsWith) {
    List<Report> result = new ArrayList<>();
    for (Report report : ExpensesStore.reports()) {
      if (employeeId != null
          && (report.getReporter() == null || !employeeId.equals(report.getReporter().getId()))) {
        continue;
      }
      if (department != null && !department.equals(report.getDepartment())) {
        continue;
      }
      if (startsWith != null
          && !startsWith.isEmpty()
          && (report.getPurpose() == null || !report.getPurpose().startsWith(startsWith))) {
        continue;
      }
      result.add(report);
    }
    return result;
  }

  private static List<Report> slice(List<Report> values, int first, int max) {
    if (first >= values.size()) {
      return new ArrayList<>();
    }
    int end = Math.min(values.size(), first + max);
    return new ArrayList<>(values.subList(first, end));
  }

  private Long id;
  private Integer version;
  private Date created;
  private String department;
  private String notes;
  private String purpose;
  private Long reporterKey;
  private Long approvedSupervisorKey;
  private String status;
  private String decisionNotes;

  public void persist() {
    if (status == null) {
      status = "DRAFT";
    }
    ExpensesStore.save(this);
  }

  public void remove() {
    ExpensesStore.remove(this);
  }

  /** Reporter submits a draft (or a rejected report) for approval. */
  public void submit() {
    String current = getStatus();
    if (!"DRAFT".equals(current) && !"REJECTED".equals(current)) {
      throw new IllegalStateException(
          "Only draft or rejected reports can be submitted (was " + current + ")");
    }
    if (expenses().isEmpty()) {
      throw new IllegalStateException("Add at least one expense before submitting");
    }
    status = "SUBMITTED";
    decisionNotes = null;
    for (Expense expense : expenses()) {
      expense.setApproval("PENDING");
      expense.setReasonDenied(null);
      expense.persist();
    }
    persist();
  }

  /** Approver approves a submitted report and all of its lines. */
  public void approve() {
    requireStatus("SUBMITTED");
    status = "APPROVED";
    decisionNotes = null;
    for (Expense expense : expenses()) {
      expense.setApproval("APPROVED");
      expense.setReasonDenied(null);
      expense.persist();
    }
    persist();
  }

  /** Approver rejects a submitted report with a required reason. */
  public void reject(String reason) {
    requireStatus("SUBMITTED");
    if (reason == null || reason.trim().isEmpty()) {
      throw new IllegalStateException("A rejection reason is required");
    }
    status = "REJECTED";
    decisionNotes = reason.trim();
    for (Expense expense : expenses()) {
      expense.setApproval("DENIED");
      expense.setReasonDenied(decisionNotes);
      expense.persist();
    }
    persist();
  }

  /** Finance marks an approved report as reimbursed. */
  public void reimburse() {
    requireStatus("APPROVED");
    status = "PAID";
    persist();
  }

  private void requireStatus(String expected) {
    if (!expected.equals(getStatus())) {
      throw new IllegalStateException("Report is " + getStatus() + ", expected " + expected);
    }
  }

  private List<Expense> expenses() {
    return id == null ? new ArrayList<>() : Expense.findExpensesByReport(id);
  }

  public String getStatus() {
    return status == null ? "DRAFT" : status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getDecisionNotes() {
    return decisionNotes;
  }

  public void setDecisionNotes(String decisionNotes) {
    this.decisionNotes = decisionNotes;
  }

  public Double getTotal() {
    double total = 0;
    for (Expense expense : expenses()) {
      if (expense.getAmount() != null) {
        total += expense.getAmount();
      }
    }
    return total;
  }

  public Employee getApprovedSupervisor() {
    return approvedSupervisorKey == null ? null : Employee.findEmployee(approvedSupervisorKey);
  }

  public void setApprovedSupervisor(Employee supervisor) {
    this.approvedSupervisorKey = supervisor == null ? null : supervisor.getId();
  }

  public Date getCreated() {
    return created;
  }

  public void setCreated(Date created) {
    this.created = created;
  }

  public String getDepartment() {
    return department;
  }

  public void setDepartment(String department) {
    this.department = department;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getNotes() {
    return notes;
  }

  public void setNotes(String notes) {
    this.notes = notes;
  }

  public String getPurpose() {
    return purpose;
  }

  public void setPurpose(String purpose) {
    this.purpose = purpose;
  }

  public Employee getReporter() {
    return reporterKey == null ? null : Employee.findEmployee(reporterKey);
  }

  public void setReporter(Employee reporter) {
    this.reporterKey = reporter == null ? null : reporter.getId();
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }
}
