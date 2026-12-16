package io.instanto.gwtrpc.fixture;

/** The integration contract against GWT's stock {@code RemoteServiceServlet}. */
class StockServletIntegrationTest extends GwtRpcIntegrationTest {

  @Override
  String implementation() {
    return FixtureServers.STOCK;
  }
}
