package io.instanto.requestfactory.editor;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorError;

/** A simple validation error attached to an editor path. */
public final class RfEditorError implements EditorError {

  private final String path;
  private final String message;
  private final Object userData;
  private boolean consumed;

  public RfEditorError(String path, String message, Object userData) {
    this.path = path;
    this.message = message;
    this.userData = userData;
  }

  @Override
  public String getAbsolutePath() {
    return path;
  }

  @Override
  public Editor<?> getEditor() {
    return null;
  }

  @Override
  public String getMessage() {
    return message;
  }

  @Override
  public String getPath() {
    return path;
  }

  @Override
  public Object getUserData() {
    return userData;
  }

  @Override
  public Object getValue() {
    return null;
  }

  @Override
  public boolean isConsumed() {
    return consumed;
  }

  @Override
  public void setConsumed(boolean consumed) {
    this.consumed = consumed;
  }
}
