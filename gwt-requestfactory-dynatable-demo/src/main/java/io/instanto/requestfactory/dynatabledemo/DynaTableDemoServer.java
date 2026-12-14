package io.instanto.requestfactory.dynatabledemo;

import com.google.gwt.sample.dynatablerf.server.SchoolCalendarService;
import com.google.web.bindery.requestfactory.server.RequestFactoryServlet;
import java.io.File;
import java.util.EnumSet;
import javax.servlet.DispatcherType;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandlerCollection;
import org.eclipse.jetty.servlet.DefaultServlet;
import org.eclipse.jetty.servlet.FilterHolder;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;

/** Serves the TeaVM DynaTable app and a stock RequestFactoryServlet. */
public final class DynaTableDemoServer {

  private DynaTableDemoServer() {}

  public static void main(String[] args) throws Exception {
    int port = args.length > 0 ? Integer.parseInt(args[0]) : 18201;
    File site = new File(args.length > 1 ? args[1] : "target/site").getAbsoluteFile();
    SchoolCalendarService.reset();

    Server server = new Server();
    ServerConnector connector = new ServerConnector(server);
    String host = System.getProperty("demo.host");
    if (host != null && !host.isEmpty()) {
      connector.setHost(host);
    }
    connector.setPort(port);
    server.addConnector(connector);
    ContextHandlerCollection contexts = new ContextHandlerCollection();

    ServletContextHandler web = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    web.setContextPath("/");
    web.setResourceBase(site.getPath());
    web.setWelcomeFiles(new String[] {"index.html"});
    ServletHolder resources = new ServletHolder("default", DefaultServlet.class);
    resources.setInitParameter("dirAllowed", "false");
    web.addServlet(resources, "/");
    web.addFilter(new FilterHolder(new NoCacheFilter()), "/*", EnumSet.of(DispatcherType.REQUEST));
    contexts.addHandler(web);

    ServletContextHandler api = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
    api.setContextPath("/app");
    api.addServlet(new ServletHolder(new RequestFactoryServlet()), "/gwtRequest");
    contexts.addHandler(api);

    server.setHandler(contexts);
    server.start();
    System.out.println("DynaTable TeaVM demo: http://localhost:" + port + "/");
    server.join();
  }
}
