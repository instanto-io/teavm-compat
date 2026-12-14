package io.instanto.requestfactory.client;

import io.instanto.requestfactory.json.Json;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** A standard-dialect RequestFactory {@code ResponseMessage}. */
public final class RfResponse {

  private final String raw;
  private final Map<String, Object> root;

  private RfResponse(String raw, Map<String, Object> root) {
    this.raw = raw;
    this.root = root;
  }

  public static RfResponse parse(String payload) {
    return new RfResponse(payload, Json.parseObject(payload));
  }

  public String raw() {
    return raw;
  }

  public boolean hasGeneralFailure() {
    return root.get("F") instanceof Map;
  }

  @SuppressWarnings("unchecked")
  public Map<String, Object> generalFailure() {
    Object failure = root.get("F");
    return failure instanceof Map ? (Map<String, Object>) failure : null;
  }

  public String failureMessage() {
    Map<String, Object> failure = generalFailure();
    if (failure == null) {
      return null;
    }
    Object message = failure.get("M");
    return message == null ? null : message.toString();
  }

  @SuppressWarnings("unchecked")
  public List<Object> results() {
    Object results = root.get("I");
    return results instanceof List ? (List<Object>) results : Collections.emptyList();
  }

  @SuppressWarnings("unchecked")
  public List<Object> operations() {
    Object operations = root.get("O");
    return operations instanceof List ? (List<Object>) operations : Collections.emptyList();
  }

  @SuppressWarnings("unchecked")
  public List<Object> statusCodes() {
    Object statuses = root.get("S");
    return statuses instanceof List ? (List<Object>) statuses : Collections.emptyList();
  }

  @SuppressWarnings("unchecked")
  public List<Object> violations() {
    Object violations = root.get("X");
    return violations instanceof List ? (List<Object>) violations : Collections.emptyList();
  }

  public Object result(int index) {
    List<Object> results = results();
    return index < results.size() ? results.get(index) : null;
  }

  public boolean success(int index) {
    List<Object> statuses = statusCodes();
    return index >= statuses.size() || Boolean.TRUE.equals(statuses.get(index));
  }
}
