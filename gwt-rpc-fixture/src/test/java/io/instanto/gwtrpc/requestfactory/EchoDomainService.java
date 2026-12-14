package io.instanto.gwtrpc.requestfactory;

/**
 * Static domain methods avoid the service-locator branch in the stock RequestFactory service layer.
 */
public final class EchoDomainService {

  private EchoDomainService() {}

  public static String hello(String name) {
    return "hello " + name;
  }

  public static int add(int left, int right) {
    return left + right;
  }
}
