package com.google.gwt.editor.client;

/** Visits an editor hierarchy. */
public class EditorVisitor {

  public <T> boolean visit(EditorContext<T> ctx) {
    return true;
  }

  public <T> void endVisit(EditorContext<T> ctx) {}
}
