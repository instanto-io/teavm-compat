package com.google.web.bindery.requestfactory.shared;

import com.google.web.bindery.event.shared.UmbrellaException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.validation.ConstraintViolation;

/** Forwards receiver callbacks to zero or more other receivers. */
public class FanoutReceiver<T> extends Receiver<T> {

  private List<Receiver<? super T>> toCall;
  private Set<Throwable> toThrow;

  public void add(Receiver<? super T> receiver) {
    if (receiver == null) {
      throw new IllegalArgumentException();
    }
    if (toCall == null) {
      toCall = new ArrayList<>();
    }
    toCall.add(receiver);
  }

  @Override
  public void onConstraintViolation(Set<ConstraintViolation<?>> violations) {
    try {
      if (toCall != null) {
        for (Receiver<? super T> receiver : toCall) {
          try {
            receiver.onConstraintViolation(violations);
          } catch (Throwable t) {
            onUncaughtThrowable(t);
          }
        }
      }
    } finally {
      finish();
    }
  }

  @Override
  public void onFailure(ServerFailure error) {
    try {
      if (toCall != null) {
        for (Receiver<? super T> receiver : toCall) {
          try {
            receiver.onFailure(error);
          } catch (Throwable t) {
            onUncaughtThrowable(t);
          }
        }
      }
    } finally {
      finish();
    }
  }

  @Override
  public void onSuccess(T response) {
    try {
      if (toCall != null) {
        for (Receiver<? super T> receiver : toCall) {
          try {
            receiver.onSuccess(response);
          } catch (Throwable t) {
            onUncaughtThrowable(t);
          }
        }
      }
    } finally {
      finish();
    }
  }

  @Deprecated
  @Override
  public void onViolation(Set<Violation> errors) {
    try {
      if (toCall != null) {
        for (Receiver<? super T> receiver : toCall) {
          try {
            receiver.onViolation(errors);
          } catch (Throwable t) {
            onUncaughtThrowable(t);
          }
        }
      }
    } finally {
      finish();
    }
  }

  protected void finish() {
    if (toThrow != null) {
      Set<Throwable> causes = toThrow;
      toThrow = null;
      throw new UmbrellaException(causes);
    }
  }

  protected void onUncaughtThrowable(Throwable t) {
    if (toThrow == null) {
      toThrow = new LinkedHashSet<>();
    }
    toThrow.add(t);
  }
}
