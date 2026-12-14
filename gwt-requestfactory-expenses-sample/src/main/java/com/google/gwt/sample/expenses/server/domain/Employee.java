package com.google.gwt.sample.expenses.server.domain;

import java.util.ArrayList;
import java.util.List;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** Simplified server-side Employee for the vendored Expenses sample. */
public class Employee {

  public static long countEmployees() {
    return ExpensesStore.EMPLOYEES.size();
  }

  public static long countEmployeesByDepartment(String department) {
    return findEmployeeEntriesByDepartment(department, 0, Integer.MAX_VALUE).size();
  }

  public static List<Employee> findAllEmployees() {
    return ExpensesStore.employees();
  }

  public static Employee findEmployee(Long id) {
    return id == null ? null : ExpensesStore.EMPLOYEES.get(id);
  }

  public static List<Employee> findEmployeeEntries(int firstResult, int maxResults) {
    List<Employee> all = ExpensesStore.employees();
    return slice(all, firstResult, maxResults);
  }

  public static List<Employee> findEmployeeEntriesByDepartment(
      String department, int firstResult, int maxResults) {
    List<Employee> filtered = new ArrayList<>();
    for (Employee employee : ExpensesStore.employees()) {
      if (department == null || department.equals(employee.getDepartment())) {
        filtered.add(employee);
      }
    }
    return slice(filtered, firstResult, maxResults);
  }

  private static List<Employee> slice(List<Employee> values, int first, int max) {
    if (first >= values.size()) {
      return new ArrayList<>();
    }
    int end = Math.min(values.size(), first + max);
    return new ArrayList<>(values.subList(first, end));
  }

  private Long id;
  private Integer version;

  @Size(min = 3, max = 30)
  private String userName;

  private String department;

  @NotNull private String displayName;

  private String password;

  private Long supervisorKey;

  public void persist() {
    ExpensesStore.save(this);
  }

  public void remove() {
    ExpensesStore.remove(this);
  }

  public String getDepartment() {
    return department;
  }

  public void setDepartment(String department) {
    this.department = department;
  }

  public String getDisplayName() {
    return displayName;
  }

  public void setDisplayName(String displayName) {
    this.displayName = displayName;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getPassword() {
    return password;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public Employee getSupervisor() {
    return supervisorKey == null ? null : findEmployee(supervisorKey);
  }

  public void setSupervisor(Employee supervisor) {
    this.supervisorKey = supervisor == null ? null : supervisor.getId();
  }

  public Long getSupervisorKey() {
    return supervisorKey;
  }

  public String getUserName() {
    return userName;
  }

  public void setUserName(String userName) {
    this.userName = userName;
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }
}
