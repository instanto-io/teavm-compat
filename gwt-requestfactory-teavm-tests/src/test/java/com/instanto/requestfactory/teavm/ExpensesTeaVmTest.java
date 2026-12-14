package com.instanto.requestfactory.teavm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import com.google.gwt.core.client.GWT;
import com.google.gwt.sample.expenses.shared.EmployeeProxy;
import com.google.gwt.sample.expenses.shared.ExpenseProxy;
import com.google.gwt.sample.expenses.shared.ExpensesRequestFactory;
import com.google.gwt.sample.expenses.shared.ReportProxy;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.teavm.junit.SkipJVM;
import org.teavm.junit.TeaVMTestRunner;

/** TeaVM client for GWT's canonical Expenses RequestFactory sample. */
@RunWith(TeaVMTestRunner.class)
@SkipJVM
public class ExpensesTeaVmTest {

  private static final String BASE =
      "http://localhost:" + RequestFactoryBrowserSuite.PORT + "/app/gwtRequest";

  private ExpensesRequestFactory factory() {
    ExpensesRequestFactory factory = GWT.create(ExpensesRequestFactory.class);
    factory.initialize(null, new SyncRequestTransport(BASE));
    return factory;
  }

  @Test
  public void countsAndFindsEmployees() {
    assertEquals(Long.valueOf(3), get(factory().employeeRequest().countEmployees()));
    assertEquals(
        Long.valueOf(2),
        get(factory().employeeRequest().countEmployeesByDepartment("Engineering")));

    EmployeeProxy grace = get(factory().employeeRequest().findEmployee(2L).with("supervisor"));
    assertEquals("Grace Hopper", grace.getDisplayName());
    assertEquals("Engineering", grace.getDepartment());
    assertNotNull(grace.getSupervisor());
    assertEquals("Ada Lovelace", grace.getSupervisor().getDisplayName());
  }

  @Test
  public void listsAndPagesEmployees() {
    List<EmployeeProxy> all = get(factory().employeeRequest().findAllEmployees());
    assertEquals(3, all.size());

    List<EmployeeProxy> page = get(factory().employeeRequest().findEmployeeEntries(1, 2));
    assertEquals(2, page.size());
    assertEquals("grace", page.get(0).getUserName());

    List<EmployeeProxy> engineering =
        get(factory().employeeRequest().findEmployeeEntriesByDepartment("Engineering", 0, 10));
    assertEquals(2, engineering.size());
  }

  @Test
  public void followsReportRelations() {
    ReportProxy report =
        get(factory().reportRequest().findReport(1L).with("reporter", "approvedSupervisor"));
    assertEquals("Conference", report.getPurpose());
    assertEquals("Engineering", report.getDepartment());
    assertEquals(1_700_000_000_000L, report.getCreated().getTime());
    assertNotNull(report.getReporter());
    assertEquals("Grace Hopper", report.getReporter().getDisplayName());
    assertNotNull(report.getApprovedSupervisor());
    assertEquals("Ada Lovelace", report.getApprovedSupervisor().getDisplayName());
  }

  @Test
  public void searchesReports() {
    assertEquals(Long.valueOf(1), get(factory().reportRequest().countReports()));
    assertEquals(
        Long.valueOf(1),
        get(factory().reportRequest().countReportsBySearch(2L, "Engineering", "Con")));
    List<ReportProxy> byEmployee = get(factory().reportRequest().findReportsByEmployee(2L));
    assertEquals(1, byEmployee.size());
    assertEquals("Conference", byEmployee.get(0).getPurpose());
  }

  @Test
  public void findsExpensesByReport() {
    List<ExpenseProxy> expenses = get(factory().expenseRequest().findExpensesByReport(1L));
    assertEquals(2, expenses.size());
    assertEquals(Double.valueOf(125.50), expenses.get(0).getAmount());
    assertEquals("Travel", expenses.get(0).getCategory());
    assertEquals(1_700_000_100_000L, expenses.get(0).getCreated().getTime());

    ExpenseProxy expense = get(factory().expenseRequest().findExpense(2L).with("report"));
    assertEquals("Meals", expense.getCategory());
    assertNotNull(expense.getReport());
    assertEquals("Conference", expense.getReport().getPurpose());
  }

  private static <T> T get(Request<T> request) {
    Object[] result = new Object[1];
    Throwable[] failure = new Throwable[1];
    request.fire(
        new Receiver<T>() {
          @Override
          public void onSuccess(T response) {
            result[0] = response;
          }

          @Override
          public void onFailure(ServerFailure error) {
            failure[0] = new IllegalStateException(error.getMessage());
          }
        });
    if (failure[0] != null) {
      throw (RuntimeException) failure[0];
    }
    return (T) result[0];
  }
}
