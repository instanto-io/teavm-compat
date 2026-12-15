package io.instanto.requestfactory.runtime;

import java.util.Collections;
import java.util.Iterator;
import javax.validation.ConstraintViolation;
import javax.validation.Path;
import javax.validation.metadata.ConstraintDescriptor;

/** A {@link ConstraintViolation} built from a RequestFactory violation message. */
public final class RfConstraintViolation implements ConstraintViolation<Object> {

  private final String message;
  private final String messageTemplate;
  private final String path;
  private final Object rootBean;
  private final Object leafBean;
  private final Class<Object> rootBeanClass;

  @SuppressWarnings("unchecked")
  public RfConstraintViolation(
      String message,
      String messageTemplate,
      String path,
      Object rootBean,
      Object leafBean,
      Class<?> rootBeanClass) {
    this.message = message;
    this.messageTemplate = messageTemplate;
    this.path = path;
    this.rootBean = rootBean;
    this.leafBean = leafBean;
    this.rootBeanClass = (Class<Object>) (rootBeanClass == null ? Object.class : rootBeanClass);
  }

  @Override
  public String getMessage() {
    return message;
  }

  @Override
  public String getMessageTemplate() {
    return messageTemplate;
  }

  @Override
  public Object getRootBean() {
    return rootBean;
  }

  @Override
  public Class<Object> getRootBeanClass() {
    return rootBeanClass;
  }

  @Override
  public Object getLeafBean() {
    return leafBean;
  }

  @Override
  public Object[] getExecutableParameters() {
    return new Object[0];
  }

  @Override
  public Object getExecutableReturnValue() {
    return null;
  }

  @Override
  public Path getPropertyPath() {
    return new Path() {
      @Override
      public Iterator<Node> iterator() {
        return Collections.<Node>emptyList().iterator();
      }

      @Override
      public String toString() {
        return path == null ? "" : path;
      }
    };
  }

  @Override
  public Object getInvalidValue() {
    return null;
  }

  @Override
  public ConstraintDescriptor<?> getConstraintDescriptor() {
    return null;
  }

  @Override
  public <U> U unwrap(Class<U> type) {
    if (type.isInstance(this)) {
      return type.cast(this);
    }
    return null;
  }
}
