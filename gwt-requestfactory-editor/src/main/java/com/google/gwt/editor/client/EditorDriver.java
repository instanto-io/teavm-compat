package com.google.gwt.editor.client;

import java.util.List;
import javax.validation.ConstraintViolation;

/** Defines common capabilities of editor drivers. */
public interface EditorDriver<T> {

  void accept(EditorVisitor visitor);

  T flush();

  List<EditorError> getErrors();

  boolean hasErrors();

  boolean isDirty();

  boolean setConstraintViolations(Iterable<ConstraintViolation<?>> violations);
}
