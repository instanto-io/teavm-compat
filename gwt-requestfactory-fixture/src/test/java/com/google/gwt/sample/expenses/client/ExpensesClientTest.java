package com.google.gwt.sample.expenses.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gwt.sample.dynatablerf.client.JvmRfTransport;
import com.google.gwt.sample.expenses.server.domain.ExpensesStore;
import com.google.gwt.sample.expenses.shared.EmployeeProxy;
import com.google.gwt.sample.expenses.shared.EmployeeRequest;
import com.google.gwt.sample.expenses.shared.ExpenseProxy;
import com.google.gwt.sample.expenses.shared.ExpensesRequestFactory;
import com.google.gwt.sample.expenses.shared.ExpensesRequestFactory_RfImpl;
import com.google.gwt.sample.expenses.shared.ReportProxy;
import com.google.web.bindery.requestfactory.server.RequestFactoryServlet;
import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.ServerFailure;
import io.instanto.requestfactory.client.RfClient;
import io.instanto.requestfactory.runtime.RfRuntime;
import java.util.Date;
import java.util.List;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * End-to-end tests against GWT's canonical Expenses RequestFactory sample (shared interfaces
 * vendored unchanged, simplified in-memory domain).
 */
class ExpensesClientTest {

  private static final String FACTORY = ExpensesRequestFactory.class.getName();

  private static Server server;
  private static ExpensesRequestFactory factory;

  @BeforeAll
  static void start() throws Exception {
    RequestFactoryServlet servlet = new RequestFactoryServlet();
    server = new Server(0);
    ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    context.setContextPath("/");
    context.addServlet(new ServletHolder(servlet), "/app/gwtRequest");
    server.setHandler(context);
    server.start();

    int port = ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    String url = "http://127.0.0.1:" + port + "/app/gwtRequest";
    factory =
        new ExpensesRequestFactory_RfImpl(
            new RfRuntime(new RfClient(url, FACTORY, new JvmRfTransport(url))));
  }

  @AfterAll
  static void stop() throws Exception {
    if (server != null) {
      server.stop();
    }
  }

  @BeforeEach
  void reset() {
    ExpensesStore.reset();
  }

  @Test
  void countsAndFindsEmployees() {
    assertEquals(Long.valueOf(3), get(factory.employeeRequest().countEmployees()));
    assertEquals(
        Long.valueOf(2), get(factory.employeeRequest().countEmployeesByDepartment("Engineering")));
    assertEquals(
        Long.valueOf(1), get(factory.employeeRequest().countEmployeesByDepartment("Research")));

    EmployeeProxy grace = get(factory.employeeRequest().findEmployee(2L).with("supervisor"));
    assertEquals("grace", grace.getUserName());
    assertEquals("Grace Hopper", grace.getDisplayName());
    assertEquals("Engineering", grace.getDepartment());
    assertNotNull(grace.getSupervisor());
    assertEquals("Ada Lovelace", grace.getSupervisor().getDisplayName());
  }

  @Test
  void listsAndPagesEmployees() {
    List<EmployeeProxy> all = get(factory.employeeRequest().findAllEmployees());
    assertEquals(3, all.size());

    List<EmployeeProxy> page = get(factory.employeeRequest().findEmployeeEntries(1, 2));
    assertEquals(2, page.size());
    assertEquals("grace", page.get(0).getUserName());

    List<EmployeeProxy> engineering =
        get(factory.employeeRequest().findEmployeeEntriesByDepartment("Engineering", 0, 10));
    assertEquals(2, engineering.size());
  }

  @Test
  void followsReportRelations() {
    ReportProxy report =
        get(factory.reportRequest().findReport(1L).with("reporter", "approvedSupervisor"));
    assertEquals("Conference", report.getPurpose());
    assertEquals("Engineering", report.getDepartment());
    assertEquals(1_700_000_000_000L, report.getCreated().getTime());
    assertNotNull(report.getReporter());
    assertEquals("Grace Hopper", report.getReporter().getDisplayName());
    assertNotNull(report.getApprovedSupervisor());
    assertEquals("Ada Lovelace", report.getApprovedSupervisor().getDisplayName());
  }

  @Test
  void searchesReports() {
    assertEquals(Long.valueOf(1), get(factory.reportRequest().countReports()));
    assertEquals(
        Long.valueOf(1),
        get(factory.reportRequest().countReportsBySearch(2L, "Engineering", "Con")));
    assertEquals(
        Long.valueOf(0),
        get(factory.reportRequest().countReportsBySearch(2L, "Engineering", "Holiday")));

    List<ReportProxy> byEmployee = get(factory.reportRequest().findReportsByEmployee(2L));
    assertEquals(1, byEmployee.size());
    assertEquals("Conference", byEmployee.get(0).getPurpose());

    List<ReportProxy> page = get(factory.reportRequest().findReportEntries(0, 10));
    assertEquals(1, page.size());
  }

  @Test
  void findsExpensesByReport() {
    List<ExpenseProxy> expenses = get(factory.expenseRequest().findExpensesByReport(1L));
    assertEquals(2, expenses.size());
    assertEquals(125.50, expenses.get(0).getAmount());
    assertEquals("Travel", expenses.get(0).getCategory());
    assertEquals(1_700_000_100_000L, expenses.get(0).getCreated().getTime());

    ExpenseProxy expense = get(factory.expenseRequest().findExpense(2L).with("report"));
    assertEquals("Meals", expense.getCategory());
    assertNotNull(expense.getReport());
    assertEquals("Conference", expense.getReport().getPurpose());
  }

  @Test
  void createsAndPersistsEmployee() {
    EmployeeRequest context = factory.employeeRequest();
    EmployeeProxy created = context.create(EmployeeProxy.class);
    created.setUserName("linus");
    created.setDisplayName("Linus Torvalds");
    created.setDepartment("Engineering");
    created.setPassword("password");

    assertNull(get(context.persist().using(created)));

    assertEquals(Long.valueOf(4), get(factory.employeeRequest().countEmployees()));
    List<EmployeeProxy> all = get(factory.employeeRequest().findAllEmployees());
    boolean found = false;
    for (EmployeeProxy employee : all) {
      if ("linus".equals(employee.getUserName())) {
        found = true;
        assertEquals("Linus Torvalds", employee.getDisplayName());
      }
    }
    assertEquals(true, found);
  }

  @Test
  void editsAndPersistsEmployee() {
    EmployeeProxy grace = get(factory.employeeRequest().findEmployee(2L));
    EmployeeRequest context = factory.employeeRequest();
    EmployeeProxy edited = context.edit(grace);
    edited.setDisplayName("Rear Admiral Grace Hopper");
    edited.setDepartment("Research");

    assertNull(get(context.persist().using(edited)));

    EmployeeProxy reloaded = get(factory.employeeRequest().findEmployee(2L));
    assertEquals("Rear Admiral Grace Hopper", reloaded.getDisplayName());
    assertEquals("Research", reloaded.getDepartment());
  }

  @Test
  void createsExpenseForReport() {
    ReportProxy report = get(factory.reportRequest().findReport(1L));
    com.google.gwt.sample.expenses.shared.ExpenseRequest context = factory.expenseRequest();
    ExpenseProxy created = context.create(ExpenseProxy.class);
    created.setAmount(42.0);
    created.setCategory("Supplies");
    created.setDescription("Notebook");
    created.setCreated(new Date(1_700_000_300_000L));
    created.setReport(report);

    assertNull(get(context.persist().using(created)));

    List<ExpenseProxy> expenses = get(factory.expenseRequest().findExpensesByReport(1L));
    assertEquals(3, expenses.size());
  }

  @Test
  void submitsApprovesAndReimbursesReport() {
    ReportProxy report =
        get(factory.reportRequest().findReport(1L).with("reporter", "approvedSupervisor"));
    assertEquals("DRAFT", report.getStatus());
    assertEquals(144.25, report.getTotal(), 0.001);

    get(factory.reportRequest().submit().using(report));
    assertEquals("SUBMITTED", get(factory.reportRequest().findReport(1L)).getStatus());
    for (ExpenseProxy expense : get(factory.expenseRequest().findExpensesByReport(1L))) {
      assertEquals("PENDING", expense.getApproval());
    }

    ReportProxy submitted = get(factory.reportRequest().findReport(1L));
    get(factory.reportRequest().approve().using(submitted));
    assertEquals("APPROVED", get(factory.reportRequest().findReport(1L)).getStatus());
    for (ExpenseProxy expense : get(factory.expenseRequest().findExpensesByReport(1L))) {
      assertEquals("APPROVED", expense.getApproval());
    }

    ReportProxy approved = get(factory.reportRequest().findReport(1L));
    get(factory.reportRequest().reimburse().using(approved));
    assertEquals("PAID", get(factory.reportRequest().findReport(1L)).getStatus());
  }

  @Test
  void rejectsSubmittedReportWithReason() {
    ReportProxy report = get(factory.reportRequest().findReport(1L));
    get(factory.reportRequest().submit().using(report));

    ReportProxy submitted = get(factory.reportRequest().findReport(1L));
    get(factory.reportRequest().reject("Missing receipt").using(submitted));

    ReportProxy rejected = get(factory.reportRequest().findReport(1L));
    assertEquals("REJECTED", rejected.getStatus());
    assertEquals("Missing receipt", rejected.getDecisionNotes());
    for (ExpenseProxy expense : get(factory.expenseRequest().findExpensesByReport(1L))) {
      assertEquals("DENIED", expense.getApproval());
      assertEquals("Missing receipt", expense.getReasonDenied());
    }
  }

  @Test
  void cannotSubmitReportWithoutExpenses() {
    com.google.gwt.sample.expenses.shared.ReportRequest context = factory.reportRequest();
    ReportProxy created = context.create(ReportProxy.class);
    created.setPurpose("Empty report");
    created.setDepartment("Engineering");
    created.setCreated(new Date(1_700_000_400_000L));
    created.setReporter(get(factory.employeeRequest().findEmployee(1L)));
    created.setApprovedSupervisor(get(factory.employeeRequest().findEmployee(1L)));
    get(context.persist().using(created));

    long reports = get(factory.reportRequest().countReports());
    ReportProxy empty = get(factory.reportRequest().findReport(reports));
    assertEquals("DRAFT", empty.getStatus());
    assertThrows(
        IllegalStateException.class, () -> get(factory.reportRequest().submit().using(empty)));
    assertEquals("DRAFT", get(factory.reportRequest().findReport(reports)).getStatus());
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
