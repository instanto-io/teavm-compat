package com.instanto.requestfactory.teavm;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;

@RunWith(Suite.class)
@Suite.SuiteClasses({
  TeaVmEntityClientTest.class,
  TypedEntityClientTest.class,
  ExpensesTeaVmTest.class,
  DefaultTransportClientTest.class,
  EditorDriverTeaVmTest.class,
  DynaPersonEditorTeaVmTest.class
})
public class RequestFactoryBrowserSuite {

  static final int PORT = 18123;

  private static Process server;

  @BeforeClass
  public static void startServer() throws Exception {
    String serverDir = new File("..", "gwt-requestfactory-browser-server/target").getPath();
    String classpath =
        serverDir
            + "/classes"
            + File.pathSeparator
            + serverDir
            + "/lib/*"
            + File.pathSeparator
            + new File("..", "gwt-requestfactory-fixture/target/classes").getPath()
            + File.pathSeparator
            + new File("..", "gwt-requestfactory-sample-shared/target/classes").getPath()
            + File.pathSeparator
            + new File("..", "gwt-requestfactory-expenses-sample/target/classes").getPath();
    ProcessBuilder builder =
        new ProcessBuilder(
            System.getProperty("java.home") + "/bin/java",
            "-cp",
            classpath,
            "com.instanto.requestfactory.browser.ServerMain",
            Integer.toString(PORT));
    builder.redirectErrorStream(true);
    builder.redirectOutput(ProcessBuilder.Redirect.INHERIT);
    server = builder.start();

    for (int attempt = 0; attempt < 100; attempt++) {
      try (Socket socket = new Socket()) {
        socket.connect(new InetSocketAddress("127.0.0.1", PORT), 200);
        return;
      } catch (Exception notReady) {
        Thread.sleep(100);
      }
    }
    throw new IllegalStateException("RequestFactory server did not start on port " + PORT);
  }

  @AfterClass
  public static void stopServer() {
    if (server != null) {
      server.destroy();
    }
  }
}
