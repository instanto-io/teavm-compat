package com.google.gwt.sample.dynatablerf.shared;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.web.bindery.requestfactory.shared.ProxyForName;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.ServiceName;
import java.lang.reflect.Method;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

/**
 * Proves that the unmodified GWT dynatablerf shared interfaces compile and expose the metadata the
 * generator will consume.
 */
class SampleSharedContractsTest {

  @Test
  void personProxyKeepsGwtMetadata() {
    ProxyForName proxyFor = PersonProxy.class.getAnnotation(ProxyForName.class);
    assertEquals("com.google.gwt.sample.dynatablerf.domain.Person", proxyFor.value());

    ServiceName service =
        DynaTableRequestFactory.SchoolCalendarRequest.class.getAnnotation(ServiceName.class);
    assertEquals("com.google.gwt.sample.dynatablerf.server.SchoolCalendarService", service.value());
  }

  @Test
  void factoryDeclaresContextMethods() throws Exception {
    assertTrue(RequestFactory.class.isAssignableFrom(DynaTableRequestFactory.class));

    Method personRequest = DynaTableRequestFactory.class.getMethod("personRequest");
    assertEquals(DynaTableRequestFactory.PersonRequest.class, personRequest.getReturnType());

    Method getPeople =
        DynaTableRequestFactory.SchoolCalendarRequest.class.getMethod(
            "getPeople", int.class, int.class, java.util.List.class);
    assertEquals(Request.class, getPeople.getReturnType());
  }

  @Test
  void generatorRegistersFactoryForGwtCreate() {
    ServiceLoader<DynaTableRequestFactory> loader =
        ServiceLoader.load(DynaTableRequestFactory.class);
    assertTrue(loader.iterator().hasNext());
    assertTrue(loader.iterator().next() instanceof DynaTableRequestFactory_RfImpl);
  }
}
