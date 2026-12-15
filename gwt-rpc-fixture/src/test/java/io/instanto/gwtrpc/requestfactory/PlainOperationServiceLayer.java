package io.instanto.gwtrpc.requestfactory;

import com.google.web.bindery.requestfactory.server.ServiceLayerDecorator;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import java.lang.reflect.Method;

/**
 * Resolves plain operation names for the probe. A production client would send the hashed operation
 * key and the stock deobfuscator would resolve it; this decorator keeps the first spike focused on
 * the JSON envelope.
 */
public class PlainOperationServiceLayer extends ServiceLayerDecorator {

  @Override
  public Class<? extends RequestFactory> resolveRequestFactory(String binaryName) {
    return EchoRequestFactory.class;
  }

  @Override
  public Class<? extends RequestContext> resolveRequestContext(String operation) {
    return EchoRequestContext.class;
  }

  @Override
  public Method resolveRequestContextMethod(String operation) {
    try {
      if ("hello".equals(operation)) {
        return EchoRequestContext.class.getMethod("hello", String.class);
      }
      if ("add".equals(operation)) {
        return EchoRequestContext.class.getMethod("add", int.class, int.class);
      }
    } catch (NoSuchMethodException e) {
      throw new AssertionError(e);
    }
    return super.resolveRequestContextMethod(operation);
  }

  @Override
  public Method resolveDomainMethod(String operation) {
    try {
      if ("hello".equals(operation)) {
        return EchoDomainService.class.getMethod("hello", String.class);
      }
      if ("add".equals(operation)) {
        return EchoDomainService.class.getMethod("add", int.class, int.class);
      }
    } catch (NoSuchMethodException e) {
      throw new AssertionError(e);
    }
    return super.resolveDomainMethod(operation);
  }
}
