package io.instanto.requestfactory.editor;

import com.google.gwt.editor.client.EditorDelegate;
import com.google.gwt.editor.client.EditorError;
import com.google.gwt.event.shared.HandlerRegistration;
import java.util.ArrayList;
import java.util.List;

/** EditorDelegate used by generated RequestFactory editor drivers. */
public final class RfEditorDelegate<T> implements EditorDelegate<T> {

  private final String path;
  private final List<EditorError> errors = new ArrayList<>();
  private boolean dirty;
  private boolean subscribed;

  public RfEditorDelegate(String path) {
    this.path = path;
  }

  @Override
  public String getPath() {
    return path;
  }

  @Override
  public void recordError(String message, Object value, Object userData) {
    errors.add(new RfEditorError(path, message, userData));
  }

  @Override
  public void setDirty(boolean dirty) {
    this.dirty = dirty;
  }

  public boolean isDirty() {
    return dirty;
  }

  public boolean isSubscribed() {
    return subscribed;
  }

  public List<EditorError> getErrors() {
    return errors;
  }

  public void clear() {
    errors.clear();
    dirty = false;
  }

  @Override
  public HandlerRegistration subscribe() {
    subscribed = true;
    return () -> subscribed = false;
  }
}
