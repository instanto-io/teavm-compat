package io.instanto.requestfactory.client;

import io.instanto.requestfactory.json.Json;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A standard-dialect RequestFactory {@code RequestMessage}.
 *
 * <p>Keys follow the GWT message interfaces: {@code F} factory, {@code I} invocations, {@code O}
 * operations. Invocations use {@code O} operation and {@code P} parameters; {@code R} property
 * references are added when needed.
 */
public final class RfRequest {

  private final String factoryToken;
  private final List<Object> invocations = new ArrayList<>();
  private final List<Object> operations = new ArrayList<>();

  public RfRequest(String factoryToken) {
    this.factoryToken = factoryToken;
  }

  public String factoryToken() {
    return factoryToken;
  }

  public RfRequest invoke(String operation, Object... parameters) {
    List<Object> values = new ArrayList<>();
    for (Object parameter : parameters) {
      values.add(parameter);
    }
    return invoke(operation, values, null);
  }

  public RfRequest invoke(String operation, List<?> parameters, List<String> propertyRefs) {
    Map<String, Object> invocation = new LinkedHashMap<>();
    invocation.put("O", operation);
    invocation.put("P", new ArrayList<>(parameters));
    if (propertyRefs != null && !propertyRefs.isEmpty()) {
      invocation.put("R", new ArrayList<>(propertyRefs));
    }
    invocations.add(invocation);
    return this;
  }

  public RfRequest operation(Map<String, Object> operation) {
    operations.add(new LinkedHashMap<>(operation));
    return this;
  }

  public Map<String, Object> toMap() {
    Map<String, Object> message = new LinkedHashMap<>();
    message.put("F", factoryToken);
    if (!invocations.isEmpty()) {
      message.put("I", invocations);
    }
    if (!operations.isEmpty()) {
      message.put("O", operations);
    }
    return message;
  }

  public String toJson() {
    return Json.stringify(toMap());
  }
}
