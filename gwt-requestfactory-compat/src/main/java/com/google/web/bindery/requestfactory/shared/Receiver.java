package com.google.web.bindery.requestfactory.shared;

import java.util.Set;
import javax.validation.ConstraintViolation;

public abstract class Receiver<V> {
  public void onFailure(ServerFailure error) {
    if (error.isFatal()) {
      throw new RuntimeException(error.getMessage());
    }
  }

  public abstract void onSuccess(V response);

  @Deprecated
  public void onViolation(Set<Violation> errors) {
    if (!errors.isEmpty()) {
      onFailure(new ServerFailure("The call failed on the server due to a ConstraintViolation"));
    }
  }

  public void onConstraintViolation(Set<ConstraintViolation<?>> violations) {
    if (!violations.isEmpty()) {
      onFailure(new ServerFailure("The call failed on the server due to a ConstraintViolation"));
    }
  }
}
