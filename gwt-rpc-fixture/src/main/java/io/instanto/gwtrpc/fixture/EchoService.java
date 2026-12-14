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
}
