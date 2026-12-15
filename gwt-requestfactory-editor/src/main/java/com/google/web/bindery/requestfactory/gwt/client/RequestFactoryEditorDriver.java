package com.google.web.bindery.requestfactory.gwt.client;

import com.google.gwt.editor.client.Editor;
import com.google.gwt.editor.client.EditorDriver;
import com.google.web.bindery.event.shared.EventBus;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.Violation;

/** The bridge between RequestFactory proxies and the GWT Editor framework. */
public interface RequestFactoryEditorDriver<P, E extends Editor<? super P>>
    extends EditorDriver<RequestContext> {

  void display(P proxy);

  void edit(P proxy, RequestContext request);

  @Override
  RequestContext flush();

  String[] getPaths();

  void initialize(E editor);

  void initialize(EventBus eventBus, RequestFactory requestFactory, E editor);

  void initialize(RequestFactory requestFactory, E editor);

  @Deprecated
  boolean setViolations(Iterable<Violation> violations);
}
