package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.client.rpc.AsyncCallback;
import java.util.List;
import java.util.Map;

/**
 * Standard GWT async companion interface. The annotation processor sees this next to {@link
 * EchoService} and generates an adapter that keeps the usual GWT call sites working on TeaVM.
 */
public interface EchoServiceAsync {

  void hello(String name, AsyncCallback<String> callback);

  void names(AsyncCallback<String[]> callback);

  void echo(EchoResult value, AsyncCallback<EchoResult> callback);

  void add(int left, int right, AsyncCallback<Integer> callback);

  void reverse(List<String> values, AsyncCallback<List<String>> callback);

  void counts(List<String> values, AsyncCallback<Map<String, Integer>> callback);

  void next(EchoKind kind, AsyncCallback<EchoKind> callback);

  void box(Box<String> value, AsyncCallback<Box<String>> callback);

  void fail(String message, AsyncCallback<Void> callback);

  void mix(
      boolean z,
      byte b,
      char c,
      short s,
      int i,
      long j,
      float f,
      double d,
      AsyncCallback<Double> callback);

  void twice(long value, AsyncCallback<Long> callback);

  void divide(double left, double right, AsyncCallback<Double> callback);

  void touch(String value, AsyncCallback<Void> callback);

  void boom(String message, AsyncCallback<String> callback);
}
