package com.google.gwt.sample.expenses.server.domain;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Simplified server-side Expense for the vendored Expenses sample. */
public class Expense {

  public static long countExpenses() {
    return ExpensesStore.EXPENSES.size();
  }

  public static List<Expense> findAllExpenses() {
    return ExpensesStore.expenses();
  }

  public static Expense findExpense(Long id) {
    return id == null ? null : ExpensesStore.EXPENSES.get(id);
  }

  public static List<Expense> findExpensesByReport(Long reportId) {
    List<Expense> result = new ArrayList<>();
    for (Expense expense : ExpensesStore.expenses()) {
      if (expense.reportId != null && expense.reportId.equals(reportId)) {
        result.add(expense);
      }
    }
    return result;
  }

  private Long id;
  private Integer version;
  private Double amount;
  private String approval;
  private String category;
  private Date created;
  private String description;
  private String reasonDenied;
  private Long reportId;

  public void persist() {
    ExpensesStore.save(this);
  }

  public void remove() {
    ExpensesStore.remove(this);
  }

  public Double getAmount() {
    return amount;
  }

  public void setAmount(Double amount) {
    this.amount = amount;
  }

  public String getApproval() {
    return approval;
  }

  public void setApproval(String approval) {
    this.approval = approval;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public Date getCreated() {
    return created;
  }

  public void setCreated(Date created) {
    this.created = created;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getReasonDenied() {
    return reasonDenied;
  }

  public void setReasonDenied(String reasonDenied) {
    this.reasonDenied = reasonDenied;
  }

  public Report getReport() {
    return reportId == null ? null : Report.findReport(reportId);
  }

  public void setReport(Report report) {
    this.reportId = report == null ? null : report.getId();
  }

  public Long getReportId() {
    return reportId;
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }
}
