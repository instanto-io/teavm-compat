package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.client.rpc.RemoteService;
import com.google.gwt.user.client.rpc.RemoteServiceRelativePath;
import java.util.List;
import java.util.Map;

@RemoteServiceRelativePath("echo")
public interface EchoService extends RemoteService {

  String hello(String name);

  String[] names();

  EchoResult echo(EchoResult value);

  int add(int left, int right);

  List<String> reverse(List<String> values);

  Map<String, Integer> counts(List<String> values);

  EchoKind next(EchoKind kind);

  Box<String> box(Box<String> value);

  void fail(String message) throws IllegalArgumentException;

  /** Every primitive parameter type, folded into a double. */
  double mix(boolean z, byte b, char c, short s, int i, long j, float f, double d);

  long twice(long value);

  double divide(double left, double right);

  /** Returns nothing. */
  void touch(String value);

  /** Throws an exception the method does not declare. */
  String boom(String message);
}
