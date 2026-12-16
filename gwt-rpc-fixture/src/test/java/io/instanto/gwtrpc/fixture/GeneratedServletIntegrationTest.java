package io.instanto.gwtrpc.fixture;

/** The integration contract against the generated, reflection-free {@code GwtRpcServlet}. */
class GeneratedServletIntegrationTest extends GwtRpcIntegrationTest {

  @Override
  String implementation() {
    return FixtureServers.GENERATED;
  }
}
