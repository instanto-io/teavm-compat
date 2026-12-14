package com.instanto.requestfactory.editor.fixture.dynatable;

import com.google.gwt.editor.client.IsEditor;
import com.google.gwt.editor.client.adapters.OptionalFieldEditor;
import com.google.gwt.sample.dynatablerf.shared.PersonProxy;

/**
 * Mirrors the dynatablerf {@code MentorSelector}: exposes an {@link OptionalFieldEditor} through
 * {@link IsEditor} so the optional mentor can be cleared or replaced while editing.
 */
public final class MentorSelector
    implements IsEditor<OptionalFieldEditor<PersonProxy, MentorNameEditor>> {

  private final OptionalFieldEditor<PersonProxy, MentorNameEditor> editor =
      OptionalFieldEditor.of(new MentorNameEditor());

  @Override
  public OptionalFieldEditor<PersonProxy, MentorNameEditor> asEditor() {
    return editor;
  }

  public MentorNameEditor subEditor() {
    return editor.createEditorForTraversal();
  }
}
