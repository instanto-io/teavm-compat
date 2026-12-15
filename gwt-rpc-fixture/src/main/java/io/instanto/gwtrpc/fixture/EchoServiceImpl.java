package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.server.rpc.RemoteServiceServlet;
import com.google.gwt.user.server.rpc.SerializationPolicy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;

/**
 * A real GWT {@link RemoteServiceServlet} used to prove wire compatibility. The only test-specific
 * hook is the policy provider: a production deployment loads the policy from its servlet context.
 */
public class EchoServiceImpl extends RemoteServiceServlet implements EchoService {

  private static final long serialVersionUID = 1L;

  private final transient SerializationPolicy policy;

  public EchoServiceImpl(SerializationPolicy policy) {
    this.policy = policy;
  }

  @Override
  protected SerializationPolicy doGetSerializationPolicy(
      HttpServletRequest request, String moduleBaseUrl, String strongName) {
    return policy;
  }

  @Override
  public String hello(String name) {
    return "hello " + name;
  }

  @Override
  public String[] names() {
    return new String[] {"alpha", "beta", "gamma"};
  }

  @Override
  public EchoResult echo(EchoResult value) {
    EchoResult copy = new EchoResult();
    copy.children = value.children == null ? null : value.children.clone();
    copy.count = value.count + 1;
    copy.created = value.created;
    copy.kind = value.kind;
    copy.kinds = value.kinds == null ? null : value.kinds.clone();
    copy.message = value.message;
    copy.notes = value.notes == null ? null : new ArrayList<>(value.notes);
    copy.numbers = value.numbers == null ? null : value.numbers.clone();
    copy.tags = value.tags == null ? null : value.tags.clone();
    return copy;
  }

  @Override
  public int add(int left, int right) {
    return left + right;
  }

  @Override
  public List<String> reverse(List<String> values) {
    List<String> reversed = new ArrayList<>();
    for (int i = values.size() - 1; i >= 0; i--) {
      reversed.add(values.get(i));
    }
    return reversed;
  }

  @Override
  public Map<String, Integer> counts(List<String> values) {
    Map<String, Integer> counts = new LinkedHashMap<>();
    for (String value : values) {
      counts.merge(value, 1, Integer::sum);
    }
    return counts;
  }

  @Override
  public EchoKind next(EchoKind kind) {
    EchoKind[] values = EchoKind.values();
    return values[(kind.ordinal() + 1) % values.length];
  }

  @Override
  public Box<String> box(Box<String> value) {
    Box<String> copy = new Box<>();
    copy.label = value.label;
    copy.value = value.value;
    copy.values = value.values == null ? null : new ArrayList<>(value.values);
    return copy;
  }

  @Override
  public void fail(String message) {
    throw new IllegalArgumentException(message);
  }
}
