package io.instanto.requestfactory.editor.codegen;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import javax.tools.StandardLocation;

/**
 * Generates {@code RequestFactoryEditorDriver} implementations.
 *
 * <p>Supports {@code LeafValueEditor} / {@code HasValue} fields, nested editors, {@code
 * ListEditor}, {@code IsEditor} wrappers, custom {@code CompositeEditor} implementations (including
 * {@code OptionalFieldEditor}) and plain {@code ValueAwareEditor} fields such as list widgets.
 */
@SupportedAnnotationTypes("*")
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public final class RequestFactoryEditorDriverProcessor extends AbstractProcessor {

  private static final String DRIVER =
      "com.google.web.bindery.requestfactory.gwt.client.RequestFactoryEditorDriver";
  private static final String EDITOR = "com.google.gwt.editor.client.Editor";
  private static final String IS_EDITOR = "com.google.gwt.editor.client.IsEditor";
  private static final String LEAF_EDITOR = "com.google.gwt.editor.client.LeafValueEditor";
  private static final String HAS_VALUE = "com.google.gwt.user.client.ui.HasValue";
  private static final String VALUE_AWARE = "com.google.gwt.editor.client.ValueAwareEditor";
  private static final String COMPOSITE_EDITOR = "com.google.gwt.editor.client.CompositeEditor";
  private static final String LIST_EDITOR = "com.google.gwt.editor.client.adapters.ListEditor";

  private Elements elements;
  private Types types;
  private final Set<String> generated = new LinkedHashSet<>();

  @Override
  public synchronized void init(ProcessingEnvironment processingEnv) {
    super.init(processingEnv);
    this.elements = processingEnv.getElementUtils();
    this.types = processingEnv.getTypeUtils();
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
    if (roundEnv.processingOver()) {
      return false;
    }
    for (Element root : roundEnv.getRootElements()) {
      if (root.getKind() != ElementKind.INTERFACE) {
        continue;
      }
      TypeElement driver = (TypeElement) root;
      DeclaredType driverType = requestFactoryEditorDriver(driver);
      if (driverType == null) {
        continue;
      }
      if (generated.add(binaryName(driver))) {
        generate(driver, driverType);
      }
    }
    return false;
  }

  private DeclaredType requestFactoryEditorDriver(TypeElement type) {
    for (TypeMirror superInterface : type.getInterfaces()) {
      if (superInterface.getKind() != TypeKind.DECLARED) {
        continue;
      }
      DeclaredType declared = (DeclaredType) superInterface;
      TypeElement element = (TypeElement) declared.asElement();
      if (element.getQualifiedName().contentEquals(DRIVER)) {
        return declared;
      }
      DeclaredType nested = requestFactoryEditorDriver(element);
      if (nested != null) {
        return nested;
      }
    }
    return null;
  }

  private void generate(TypeElement driver, DeclaredType driverType) {
    TypeMirror proxyType = driverType.getTypeArguments().get(0);
    TypeMirror editorType = driverType.getTypeArguments().get(1);
    if (proxyType.getKind() != TypeKind.DECLARED || editorType.getKind() != TypeKind.DECLARED) {
      return;
    }
    TypeElement proxy = (TypeElement) ((DeclaredType) proxyType).asElement();
    TypeElement editor = (TypeElement) ((DeclaredType) editorType).asElement();
    if (editor.getKind() != ElementKind.CLASS) {
      processingEnv
          .getMessager()
          .printMessage(
              Diagnostic.Kind.ERROR,
              "@RequestFactoryEditorDriver requires a concrete editor class: " + editor,
              driver);
      return;
    }

    List<ListBinding> listBindings = new ArrayList<>();
    List<CompositeBinding> compositeBindings = new ArrayList<>();
    List<ValueAwareBinding> valueAwareBindings = new ArrayList<>();
    List<EditorNode> editorNodes = new ArrayList<>();
    List<Binding> bindings =
        bindings(editor, proxy, listBindings, compositeBindings, valueAwareBindings, editorNodes);
    if (bindings.isEmpty()
        && listBindings.isEmpty()
        && compositeBindings.isEmpty()
        && valueAwareBindings.isEmpty()) {
      processingEnv
          .getMessager()
          .printMessage(
              Diagnostic.Kind.WARNING,
              "No editable fields found for " + driver + "; generating an empty driver",
              driver);
    }

    String packageName = packageName(editor);
    String className = flattenedName(driver) + "_RfEditorDriver";
    String proxyName = proxy.getQualifiedName().toString();
    String editorName = editor.getQualifiedName().toString();
    String driverName = driver.getQualifiedName().toString();

    StringBuilder out = new StringBuilder();
    if (!packageName.isEmpty()) {
      out.append("package ").append(packageName).append(";\n\n");
    }
    out.append("// Generated by requestfactory-editor-codegen. Do not edit.\n");
    out.append("@SuppressWarnings(\"unchecked\")\n");
    out.append("public final class ")
        .append(className)
        .append(" implements ")
        .append(driverName)
        .append(" {\n\n");
    out.append("  private ").append(editorName).append(" editor;\n");
    out.append("  private ").append(proxyName).append(" proxy;\n");
    out.append("  private com.google.web.bindery.requestfactory.shared.RequestContext context;\n");
    out.append("  private final java.util.List<com.google.gwt.editor.client.EditorError>")
        .append(" errors = new java.util.ArrayList<>();\n");
    out.append(
            "  private final java.util.List<io.instanto.requestfactory.editor.RfEditorDelegate<?>>")
        .append(" delegates = new java.util.ArrayList<>();\n");
    out.append(
            "  private final java.util.HashMap<String, io.instanto.requestfactory.editor.RfEditorDelegate<?>>")
        .append(" delegateByPath = new java.util.HashMap<>();\n");
    for (CompositeBinding composite : compositeBindings) {
      out.append("  private final java.util.HashMap<Object, Object> ")
          .append(composite.mapField)
          .append(" = new java.util.HashMap<>();\n");
    }
    out.append("\n");

    out.append("  public ").append(className).append("() {\n  }\n\n");

    out.append("  @Override public void initialize(")
        .append(editorName)
        .append(" editor) {\n    this.editor = editor;\n    initializeDelegate();\n  }\n\n");
    out.append("  @Override public void initialize(")
        .append("com.google.web.bindery.event.shared.EventBus eventBus, ")
        .append("com.google.web.bindery.requestfactory.shared.RequestFactory requestFactory, ")
        .append(editorName)
        .append(" editor) {\n    this.editor = editor;\n")
        .append("    initializeDelegate();\n  }\n\n");
    out.append("  @Override public void initialize(")
        .append("com.google.web.bindery.requestfactory.shared.RequestFactory requestFactory, ")
        .append(editorName)
        .append(" editor) {\n    this.editor = editor;\n")
        .append("    initializeDelegate();\n  }\n\n");
    out.append("  private void initializeDelegate() {\n")
        .append("    delegates.clear();\n")
        .append("    delegateByPath.clear();\n")
        .append("    attachDelegate(editor, \"\");\n");
    for (EditorNode node : editorNodes) {
      out.append("    attachDelegate(")
          .append(node.editorAccess)
          .append(", \"")
          .append(node.path)
          .append("\");\n");
    }
    out.append("  }\n\n");
    out.append("  private void attachDelegate(Object target, String path) {\n")
        .append(
            "    if (((Object) target) instanceof com.google.gwt.editor.client.HasEditorDelegate) {\n")
        .append("      io.instanto.requestfactory.editor.RfEditorDelegate<Object> delegate =\n")
        .append("          new io.instanto.requestfactory.editor.RfEditorDelegate<>(path);\n")
        .append("      ((com.google.gwt.editor.client.HasEditorDelegate) (Object) target)")
        .append(".setDelegate(delegate);\n")
        .append("      delegates.add(delegate);\n")
        .append("      delegateByPath.put(path, delegate);\n")
        .append("    }\n  }\n\n");

    out.append("  @Override public void display(").append(proxyName).append(" proxy) {\n");
    for (Binding binding : bindings) {
      out.append("    if (")
          .append(binding.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(binding.fieldAccess)
          .append(".setValue(")
          .append(binding.getterAccess)
          .append(");\n")
          .append("    }\n");
    }
    for (ListBinding list : listBindings) {
      out.append("    if (")
          .append(list.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(list.fieldAccess)
          .append(".setEditorChain(new com.google.gwt.editor.client.CompositeEditor.EditorChain<")
          .append(list.elementType)
          .append(", ")
          .append(list.editorType)
          .append(">() {\n")
          .append("        public void attach(")
          .append(list.elementType)
          .append(" value, ")
          .append(list.editorType)
          .append(" subEditor) {\n")
          .append("          ")
          .append(list.displayHelper)
          .append("(subEditor, value);\n")
          .append("          attachDelegate(subEditor, \"")
          .append(list.path)
          .append("\");\n")
          .append("        }\n")
          .append("        public void detach(")
          .append(list.editorType)
          .append(" subEditor) {\n")
          .append("        }\n")
          .append("        public ")
          .append(list.elementType)
          .append(" getValue(")
          .append(list.editorType)
          .append(" subEditor) {\n")
          .append("          return null;\n")
          .append("        }\n")
          .append("      });\n")
          .append("      ")
          .append(list.fieldAccess)
          .append(".setValue(")
          .append(list.getterAccess)
          .append(");\n")
          .append("    }\n");
    }
    for (CompositeBinding composite : compositeBindings) {
      out.append("    if (")
          .append(composite.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(composite.fieldAccess)
          .append(".setEditorChain(")
          .append("new com.google.gwt.editor.client.CompositeEditor.EditorChain<")
          .append(composite.valueType)
          .append(", ")
          .append(composite.editorType)
          .append(">() {\n")
          .append("        public void attach(")
          .append(composite.valueType)
          .append(" value, ")
          .append(composite.editorType)
          .append(" subEditor) {\n")
          .append("          ")
          .append(composite.mapField)
          .append(".put(subEditor, value);\n")
          .append("          ")
          .append(composite.displayHelper)
          .append("(subEditor, value);\n")
          .append("          attachDelegate(subEditor, \"")
          .append(composite.path)
          .append("\");\n")
          .append("        }\n")
          .append("        public void detach(")
          .append(composite.editorType)
          .append(" subEditor) {\n")
          .append("          ")
          .append(composite.mapField)
          .append(".remove(subEditor);\n")
          .append("        }\n")
          .append("        public ")
          .append(composite.valueType)
          .append(" getValue(")
          .append(composite.editorType)
          .append(" subEditor) {\n")
          .append("          ")
          .append(composite.valueType)
          .append(" value = (")
          .append(composite.valueType)
          .append(") ")
          .append(composite.mapField)
          .append(".get(subEditor);\n")
          .append("          ")
          .append(composite.flushHelper)
          .append("(subEditor, value);\n")
          .append("          return value;\n")
          .append("        }\n")
          .append("      });\n")
          .append("      ")
          .append(composite.fieldAccess)
          .append(".setValue(")
          .append(composite.getterAccess)
          .append(");\n")
          .append("    }\n");
    }
    for (ValueAwareBinding valueAware : valueAwareBindings) {
      out.append("    if (")
          .append(valueAware.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(valueAware.fieldAccess)
          .append(".setValue(")
          .append(valueAware.getterAccess)
          .append(");\n")
          .append("    }\n");
    }
    out.append("  }\n\n");

    out.append("  @Override public void edit(")
        .append(proxyName)
        .append(" proxy, com.google.web.bindery.requestfactory.shared.RequestContext context) {\n")
        .append("    this.context = context;\n")
        .append("    this.proxy = (")
        .append(proxyName)
        .append(") context.edit((com.google.web.bindery.requestfactory.shared.BaseProxy) proxy);\n")
        .append("    for (io.instanto.requestfactory.editor.RfEditorDelegate<?> delegate")
        .append(" : delegates) delegate.clear();\n")
        .append("    display(this.proxy);\n  }\n\n");

    out.append("  @Override public com.google.web.bindery.requestfactory.shared.RequestContext")
        .append(" flush() {\n")
        .append(
            "    if (context == null) throw new IllegalStateException(\"edit() was not called\");\n");
    for (Binding binding : bindings) {
      if (binding.setterName == null) {
        continue;
      }
      out.append("    if (")
          .append(binding.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(binding.proxyAccess)
          .append(".")
          .append(binding.setterName)
          .append("((")
          .append(binding.setterType)
          .append(") ")
          .append(binding.fieldAccess)
          .append(".getValue());\n")
          .append("    }\n");
    }
    for (ListBinding list : listBindings) {
      out.append("    if (")
          .append(list.nullCheck)
          .append(") {\n")
          .append("      java.util.List<")
          .append(list.elementType)
          .append("> values = ")
          .append(list.fieldAccess)
          .append(".getList();\n")
          .append("      if (values != null) {\n")
          .append("        for (int i = 0; i < values.size() && i < ")
          .append(list.fieldAccess)
          .append(".getEditors().size(); i++) {\n")
          .append("          ")
          .append(list.flushHelper)
          .append("(")
          .append(list.fieldAccess)
          .append(".getEditors().get(i), values.get(i));\n")
          .append("        }\n")
          .append("      }\n")
          .append("    }\n");
    }
    for (CompositeBinding composite : compositeBindings) {
      out.append("    if (")
          .append(composite.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(composite.fieldAccess)
          .append(".flush();\n");
      if (composite.writeBack) {
        out.append("      ")
            .append(composite.proxyAccess)
            .append(".")
            .append(composite.setterName)
            .append("((")
            .append(composite.setterType)
            .append(") ")
            .append(composite.fieldAccess)
            .append(".getValue());\n");
      }
      out.append("    }\n");
    }
    for (ValueAwareBinding valueAware : valueAwareBindings) {
      out.append("    if (")
          .append(valueAware.nullCheck)
          .append(") {\n")
          .append("      ")
          .append(valueAware.fieldAccess)
          .append(".flush();\n")
          .append("    }\n");
    }
    for (EditorNode node : editorNodes) {
      if (node.setterName == null) {
        continue;
      }
      out.append("    if (")
          .append(node.nullCheck)
          .append(") ")
          .append(node.proxyAccess)
          .append(".")
          .append(node.setterName)
          .append("((")
          .append(node.setterType)
          .append(") ")
          .append(node.valueExpression)
          .append(");\n");
    }
    out.append("    for (io.instanto.requestfactory.editor.RfEditorDelegate<?> delegate")
        .append(" : delegates) delegate.setDirty(false);\n")
        .append("    return context;\n  }\n\n");

    for (ListBinding list : listBindings) {
      out.append("  private void ")
          .append(list.displayHelper)
          .append("(")
          .append(list.editorType)
          .append(" subEditor, ")
          .append(list.elementType)
          .append(" value) {\n")
          .append("    if (value == null) return;\n");
      for (Binding binding : list.displayBindings) {
        out.append("    if (")
            .append(binding.nullCheck)
            .append(") ")
            .append(binding.fieldAccess)
            .append(".setValue(")
            .append(binding.getterAccess)
            .append(");\n");
      }
      out.append("  }\n\n");
      out.append("  private void ")
          .append(list.flushHelper)
          .append("(")
          .append(list.editorType)
          .append(" subEditor, ")
          .append(list.elementType)
          .append(" value) {\n")
          .append("    if (value == null) return;\n");
      for (Binding binding : list.flushBindings) {
        out.append("    if (")
            .append(binding.nullCheck)
            .append(") ")
            .append(binding.proxyAccess)
            .append(".")
            .append(binding.setterName)
            .append("((")
            .append(binding.setterType)
            .append(") ")
            .append(binding.fieldAccess)
            .append(".getValue());\n");
      }
      out.append("  }\n\n");
    }
    for (CompositeBinding composite : compositeBindings) {
      out.append("  private void ")
          .append(composite.displayHelper)
          .append("(")
          .append(composite.editorType)
          .append(" subEditor, ")
          .append(composite.valueType)
          .append(" value) {\n")
          .append("    if (value == null) return;\n");
      if (composite.subValueAware) {
        out.append("    subEditor.setValue(value);\n");
      }
      for (Binding binding : composite.bindings) {
        out.append("    if (")
            .append(binding.nullCheck)
            .append(") ")
            .append(binding.fieldAccess)
            .append(".setValue(")
            .append(binding.getterAccess)
            .append(");\n");
      }
      out.append("  }\n\n");
      out.append("  private void ")
          .append(composite.flushHelper)
          .append("(")
          .append(composite.editorType)
          .append(" subEditor, ")
          .append(composite.valueType)
          .append(" value) {\n")
          .append("    if (value == null) return;\n");
      if (composite.subValueAware) {
        out.append("    subEditor.flush();\n");
      }
      for (Binding binding : composite.bindings) {
        if (binding.setterName == null) {
          continue;
        }
        out.append("    if (")
            .append(binding.nullCheck)
            .append(") ")
            .append(binding.proxyAccess)
            .append(".")
            .append(binding.setterName)
            .append("((")
            .append(binding.setterType)
            .append(") ")
            .append(binding.fieldAccess)
            .append(".getValue());\n");
      }
      out.append("  }\n\n");
    }

    Set<String> paths = new LinkedHashSet<>();
    for (Binding binding : bindings) {
      paths.add(binding.path);
    }
    for (ListBinding list : listBindings) {
      paths.add(list.path);
    }
    for (CompositeBinding composite : compositeBindings) {
      paths.add(composite.path);
    }
    for (ValueAwareBinding valueAware : valueAwareBindings) {
      paths.add(valueAware.path);
    }
    out.append("  @Override public String[] getPaths() {\n").append("    return new String[] {");
    int pathIndex = 0;
    for (String path : paths) {
      if (pathIndex++ > 0) {
        out.append(", ");
      }
      out.append('"').append(path).append('"');
    }
    out.append("};\n  }\n\n");

    out.append("  @Override public void accept(")
        .append("com.google.gwt.editor.client.EditorVisitor visitor) {\n")
        .append("    io.instanto.requestfactory.editor.RfEditorContext<Object> root =\n")
        .append("        new io.instanto.requestfactory.editor.RfEditorContext<>(")
        .append("\"\", editor, proxy, null, delegateByPath.get(\"\"));\n")
        .append("    if (!visitor.visit(root)) return;\n");
    for (Binding binding : bindings) {
      emitVisit(
          out,
          binding.path,
          binding.fieldAccess,
          binding.nullCheck,
          binding.getterAccess,
          binding.proxyAccess,
          binding.setterName,
          binding.setterType);
    }
    for (EditorNode node : editorNodes) {
      emitVisit(
          out,
          node.path,
          node.editorAccess,
          node.nullCheck,
          node.valueExpression,
          node.proxyAccess,
          node.setterName,
          node.setterType);
    }
    out.append("    visitor.endVisit(root);\n  }\n\n");
    out.append("  @Override public java.util.List<com.google.gwt.editor.client.EditorError>")
        .append(" getErrors() {\n")
        .append("    java.util.List<com.google.gwt.editor.client.EditorError> result =")
        .append(" new java.util.ArrayList<>(errors);\n")
        .append("    for (io.instanto.requestfactory.editor.RfEditorDelegate<?> delegate")
        .append(" : delegates) result.addAll(delegate.getErrors());\n")
        .append("    return result;\n  }\n\n");
    out.append("  @Override public boolean hasErrors() {\n")
        .append("    return !getErrors().isEmpty();\n  }\n\n");
    out.append("  @Override public boolean isDirty() {\n")
        .append("    for (io.instanto.requestfactory.editor.RfEditorDelegate<?> delegate")
        .append(" : delegates) if (delegate.isDirty()) return true;\n")
        .append("    if (proxy == null) return false;\n");
    for (Binding binding : bindings) {
      out.append("    if (")
          .append(binding.nullCheck)
          .append(" && !java.util.Objects.equals(")
          .append(binding.getterAccess)
          .append(", ")
          .append(binding.fieldAccess)
          .append(".getValue())) return true;\n");
    }
    for (CompositeBinding composite : compositeBindings) {
      if (!composite.writeBack) {
        continue;
      }
      out.append("    if (")
          .append(composite.nullCheck)
          .append(" && !java.util.Objects.equals(")
          .append(composite.getterAccess)
          .append(", ")
          .append(composite.fieldAccess)
          .append(".getValue())) return true;\n");
    }
    out.append("    return false;\n  }\n\n");
    out.append("  @Override public boolean setConstraintViolations(")
        .append("Iterable<javax.validation.ConstraintViolation<?>> violations) {\n")
        .append("    errors.clear();\n")
        .append("    if (violations != null) {\n")
        .append("      for (javax.validation.ConstraintViolation<?> violation : violations) {\n")
        .append("        errors.add(new io.instanto.requestfactory.editor.RfEditorError(")
        .append("violation.getPropertyPath().toString(), violation.getMessage(), violation));\n")
        .append("      }\n    }\n")
        .append("    return !errors.isEmpty();\n  }\n\n");
    out.append("  @Override @Deprecated public boolean setViolations(")
        .append("Iterable<com.google.web.bindery.requestfactory.shared.Violation> violations) {\n")
        .append("    errors.clear();\n")
        .append("    if (violations != null) {\n")
        .append("      for (com.google.web.bindery.requestfactory.shared.Violation violation")
        .append(" : violations) {\n")
        .append("        errors.add(new io.instanto.requestfactory.editor.RfEditorError(")
        .append("violation.getPath(), violation.getMessage(), violation));\n")
        .append("      }\n    }\n")
        .append("    return !errors.isEmpty();\n  }\n");
    out.append("}\n");

    writeSource(packageName, className, out, driver);
    writeServiceFile(driver, packageName.isEmpty() ? className : packageName + "." + className);
  }

  // ------------------------------------------------------------------
  // Binding discovery
  // ------------------------------------------------------------------

  private List<Binding> bindings(
      TypeElement editor,
      TypeElement proxy,
      List<ListBinding> lists,
      List<CompositeBinding> composites,
      List<ValueAwareBinding> valueAwares,
      List<EditorNode> editorNodes) {
    List<Binding> result = new ArrayList<>();
    collect(
        editor,
        proxy,
        "editor",
        "proxy",
        "",
        "proxy != null",
        result,
        lists,
        composites,
        valueAwares,
        editorNodes,
        0);
    return result;
  }

  private List<Binding> bindingsForSubEditor(TypeElement editor, TypeElement proxy) {
    List<Binding> result = new ArrayList<>();
    collect(
        editor,
        proxy,
        "subEditor",
        "value",
        "",
        "value != null",
        result,
        new ArrayList<>(),
        new ArrayList<>(),
        new ArrayList<>(),
        new ArrayList<>(),
        0);
    return result;
  }

  private void collect(
      TypeElement editor,
      TypeElement proxy,
      String editorAccess,
      String proxyAccess,
      String prefix,
      String nullCheck,
      List<Binding> result,
      List<ListBinding> lists,
      List<CompositeBinding> composites,
      List<ValueAwareBinding> valueAwares,
      List<EditorNode> editorNodes,
      int depth) {
    if (depth > 6) {
      return;
    }
    for (VariableElement field : ElementFilter.fieldsIn(elements.getAllMembers(editor))) {
      if (field.getModifiers().contains(Modifier.STATIC)
          || field.getModifiers().contains(Modifier.PRIVATE)
          || hasAnnotation(field, EDITOR + ".Ignore")) {
        continue;
      }
      TypeMirror declaredType = field.asType();
      String path = annotationValue(field, EDITOR + ".Path");
      if (path == null || path.isEmpty()) {
        path = field.getSimpleName().toString();
      }
      String fullPath = prefix.isEmpty() ? path : prefix + "." + path;
      Accessor accessor = accessor(proxy, path);
      if (accessor == null) {
        continue;
      }
      String access = proxyAccess + "." + accessor.getterName + "()";

      String accessExpr = editorAccess + "." + field.getSimpleName();
      TypeMirror effectiveType = declaredType;
      DeclaredType isEditorType = supertype(declaredType, IS_EDITOR);
      if (isEditorType != null) {
        TypeMirror unwrapped = typeArgument(isEditorType, 0);
        if (unwrapped == null || unwrapped.getKind() != TypeKind.DECLARED) {
          continue;
        }
        effectiveType = unwrapped;
        accessExpr = accessExpr + ".asEditor()";
      }

      if (isListEditor(effectiveType)) {
        DeclaredType listType = (DeclaredType) effectiveType;
        TypeMirror elementType = typeArgument(listType, 0);
        TypeMirror subEditorType = typeArgument(listType, 1);
        if (elementType == null
            || subEditorType == null
            || elementType.getKind() != TypeKind.DECLARED
            || subEditorType.getKind() != TypeKind.DECLARED) {
          continue;
        }
        TypeElement elementProxy = (TypeElement) ((DeclaredType) elementType).asElement();
        TypeElement subEditor = (TypeElement) ((DeclaredType) subEditorType).asElement();
        ListBinding list = new ListBinding();
        list.fieldAccess = accessExpr;
        list.getterAccess = access;
        list.nullCheck = nullCheck;
        list.path = fullPath;
        list.elementType = elementType.toString();
        list.editorType = subEditorType.toString();
        list.displayBindings = bindingsForSubEditor(subEditor, elementProxy);
        list.flushBindings = bindingsForSubEditor(subEditor, elementProxy);
        list.displayHelper = "displayList" + lists.size();
        list.flushHelper = "flushList" + lists.size();
        lists.add(list);
        addEditorNode(
            editorNodes,
            accessExpr,
            fullPath,
            access,
            nullCheck,
            proxyAccess,
            accessor.setterName,
            accessor.setterType);
      } else if (isCompositeEditor(effectiveType)) {
        DeclaredType compositeType = supertype(effectiveType, COMPOSITE_EDITOR);
        TypeMirror valueType = compositeType == null ? null : typeArgument(compositeType, 1);
        TypeMirror subEditorType = compositeType == null ? null : typeArgument(compositeType, 2);
        if (valueType == null
            || subEditorType == null
            || valueType.getKind() != TypeKind.DECLARED
            || subEditorType.getKind() != TypeKind.DECLARED) {
          continue;
        }
        TypeElement valueProxy = (TypeElement) ((DeclaredType) valueType).asElement();
        TypeElement subEditor = (TypeElement) ((DeclaredType) subEditorType).asElement();
        CompositeBinding composite = new CompositeBinding();
        composite.fieldAccess = accessExpr;
        composite.getterAccess = access;
        composite.proxyAccess = proxyAccess;
        composite.nullCheck = nullCheck;
        composite.path = fullPath;
        composite.valueType = valueType.toString();
        composite.editorType = subEditorType.toString();
        composite.subValueAware = isValueAware(subEditorType);
        composite.bindings = bindingsForSubEditor(subEditor, valueProxy);
        composite.writeBack = isLeaf(effectiveType);
        if (composite.writeBack) {
          composite.setterName = accessor.setterName;
          composite.setterType = accessor.setterType;
        }
        composite.mapField = "compositeValues" + composites.size();
        composite.displayHelper = "displayComposite" + composites.size();
        composite.flushHelper = "flushComposite" + composites.size();
        composites.add(composite);
        addEditorNode(
            editorNodes,
            accessExpr,
            fullPath,
            access,
            nullCheck,
            proxyAccess,
            accessor.setterName,
            accessor.setterType);
      } else if (isLeaf(effectiveType)) {
        Binding binding = new Binding();
        binding.fieldAccess = accessExpr;
        binding.getterAccess = access;
        binding.proxyAccess = proxyAccess;
        binding.nullCheck = nullCheck;
        binding.path = fullPath;
        binding.setterName = accessor.setterName;
        binding.setterType = accessor.setterType;
        result.add(binding);
      } else if (isValueAware(effectiveType)) {
        ValueAwareBinding valueAware = new ValueAwareBinding();
        valueAware.fieldAccess = accessExpr;
        valueAware.getterAccess = access;
        valueAware.nullCheck = nullCheck;
        valueAware.path = fullPath;
        valueAwares.add(valueAware);
        addEditorNode(
            editorNodes,
            accessExpr,
            fullPath,
            access,
            nullCheck,
            proxyAccess,
            accessor.setterName,
            accessor.setterType);
      } else if (isEditor(effectiveType)
          && accessor.getterName != null
          && accessor.getterType != null
          && accessor.getterType.getKind() == TypeKind.DECLARED) {
        TypeElement nestedEditor = (TypeElement) ((DeclaredType) effectiveType).asElement();
        TypeElement nestedProxy = (TypeElement) ((DeclaredType) accessor.getterType).asElement();
        addEditorNode(
            editorNodes,
            accessExpr,
            fullPath,
            access,
            nullCheck,
            proxyAccess,
            accessor.setterName,
            accessor.setterType);
        collect(
            nestedEditor,
            nestedProxy,
            accessExpr,
            access,
            fullPath,
            nullCheck + " && " + access + " != null",
            result,
            lists,
            composites,
            valueAwares,
            editorNodes,
            depth + 1);
      }
    }
  }

  private void addEditorNode(
      List<EditorNode> nodes,
      String access,
      String path,
      String valueExpression,
      String nullCheck,
      String proxyAccess,
      String setterName,
      String setterType) {
    EditorNode node = new EditorNode();
    node.editorAccess = access;
    node.path = path;
    node.valueExpression = valueExpression;
    node.nullCheck = nullCheck;
    node.proxyAccess = proxyAccess;
    node.setterName = setterName;
    node.setterType = setterType;
    nodes.add(node);
  }

  private boolean isListEditor(TypeMirror type) {
    return isAssignableTo(type, LIST_EDITOR);
  }

  private boolean isCompositeEditor(TypeMirror type) {
    return isAssignableTo(type, COMPOSITE_EDITOR);
  }

  private boolean isValueAware(TypeMirror type) {
    return isAssignableTo(type, VALUE_AWARE);
  }

  private boolean isAssignableTo(TypeMirror type, String qualifiedName) {
    if (type.getKind() != TypeKind.DECLARED) {
      return false;
    }
    TypeElement target = elements.getTypeElement(qualifiedName);
    return target != null
        && types.isAssignable(types.erasure(type), types.erasure(target.asType()));
  }

  private TypeMirror typeArgument(DeclaredType type, int index) {
    List<? extends TypeMirror> arguments = type.getTypeArguments();
    return index < arguments.size() ? arguments.get(index) : null;
  }

  /** Finds a supertype (including the type itself) by qualified name. */
  private DeclaredType supertype(TypeMirror type, String qualifiedName) {
    if (type.getKind() != TypeKind.DECLARED) {
      return null;
    }
    List<TypeMirror> queue = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    queue.add(type);
    for (int i = 0; i < queue.size(); i++) {
      TypeMirror current = queue.get(i);
      if (current.getKind() != TypeKind.DECLARED) {
        continue;
      }
      DeclaredType declared = (DeclaredType) current;
      TypeElement element = (TypeElement) declared.asElement();
      if (element.getQualifiedName().contentEquals(qualifiedName)) {
        return declared;
      }
      if (!seen.add(element.getQualifiedName().toString())) {
        continue;
      }
      queue.addAll(types.directSupertypes(current));
    }
    return null;
  }

  private Accessor accessor(TypeElement proxy, String path) {
    String cap = capitalize(path);
    Accessor accessor = new Accessor();
    for (ExecutableElement method : ElementFilter.methodsIn(elements.getAllMembers(proxy))) {
      String name = method.getSimpleName().toString();
      if (method.getParameters().isEmpty()
          && method.getReturnType().getKind() != TypeKind.VOID
          && (name.equals("get" + cap) || name.equals("is" + cap))) {
        accessor.getterName = name;
        accessor.getterType = method.getReturnType();
      } else if (name.equals("set" + cap) && method.getParameters().size() == 1) {
        accessor.setterName = name;
        accessor.setterType = method.getParameters().get(0).asType().toString();
      }
    }
    if (accessor.getterName == null && accessor.setterName == null) {
      return null;
    }
    return accessor;
  }

  private boolean isEditor(TypeMirror fieldType) {
    TypeElement editor = elements.getTypeElement(EDITOR);
    return editor != null
        && fieldType.getKind() == TypeKind.DECLARED
        && types.isAssignable(types.erasure(fieldType), types.erasure(editor.asType()));
  }

  private boolean isLeaf(TypeMirror fieldType) {
    TypeMirror erased = types.erasure(fieldType);
    for (String name : new String[] {LEAF_EDITOR, HAS_VALUE}) {
      TypeElement type = elements.getTypeElement(name);
      if (type != null && types.isAssignable(erased, types.erasure(type.asType()))) {
        return true;
      }
    }
    return false;
  }

  private boolean hasAnnotation(Element element, String annotationName) {
    for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
      TypeElement annotation = (TypeElement) mirror.getAnnotationType().asElement();
      if (annotation.getQualifiedName().contentEquals(annotationName)) {
        return true;
      }
    }
    return false;
  }

  private String annotationValue(Element element, String annotationName) {
    for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
      TypeElement annotation = (TypeElement) mirror.getAnnotationType().asElement();
      if (!annotation.getQualifiedName().contentEquals(annotationName)) {
        continue;
      }
      for (Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry :
          mirror.getElementValues().entrySet()) {
        if (entry.getKey().getSimpleName().contentEquals("value")) {
          return entry.getValue().getValue().toString();
        }
      }
    }
    return null;
  }

  private void emitVisit(
      StringBuilder out,
      String path,
      String editorAccess,
      String nullCheck,
      String valueExpression,
      String proxyAccess,
      String setterName,
      String setterType) {
    String value = "(" + nullCheck + ") ? " + valueExpression + " : null";
    out.append("    { io.instanto.requestfactory.editor.RfEditorContext<Object> c =\n")
        .append("        new io.instanto.requestfactory.editor.RfEditorContext<>(")
        .append("\"")
        .append(path)
        .append("\", ")
        .append(editorAccess)
        .append(", ")
        .append(value)
        .append(", ");
    if (setterName == null) {
      out.append("null");
    } else {
      out.append("value -> { if (")
          .append(nullCheck)
          .append(") ")
          .append(proxyAccess)
          .append(".")
          .append(setterName)
          .append("((")
          .append(setterType)
          .append(") value); }");
    }
    out.append(", delegateByPath.get(\"")
        .append(path)
        .append("\"));\n")
        .append("      if (visitor.visit(c)) visitor.endVisit(c);\n")
        .append("    }\n");
  }

  private void writeSource(
      String packageName, String className, CharSequence source, Element origin) {
    try {
      JavaFileObject file =
          processingEnv
              .getFiler()
              .createSourceFile(
                  packageName.isEmpty() ? className : packageName + "." + className, origin);
      try (Writer writer = file.openWriter()) {
        writer.write(source.toString());
      }
    } catch (IOException e) {
      processingEnv
          .getMessager()
          .printMessage(Diagnostic.Kind.ERROR, "Could not write " + className + ": " + e, origin);
    }
  }

  private void writeServiceFile(TypeElement driver, String implName) {
    try {
      javax.tools.FileObject resource =
          processingEnv
              .getFiler()
              .createResource(
                  StandardLocation.CLASS_OUTPUT,
                  "",
                  "META-INF/services/" + binaryName(driver),
                  driver);
      try (Writer writer = resource.openWriter()) {
        writer.write(implName);
        writer.write("\n");
      }
    } catch (IOException e) {
      processingEnv
          .getMessager()
          .printMessage(
              Diagnostic.Kind.WARNING,
              "Could not write GWT.create service file for " + binaryName(driver) + ": " + e,
              driver);
    }
  }

  private String packageName(TypeElement type) {
    PackageElement packageElement = elements.getPackageOf(type);
    return packageElement.isUnnamed() ? "" : packageElement.getQualifiedName().toString();
  }

  private String binaryName(TypeElement type) {
    return elements.getBinaryName(type).toString();
  }

  private String flattenedName(TypeElement type) {
    List<String> parts = new ArrayList<>();
    Element current = type;
    while (current instanceof TypeElement) {
      parts.add(0, current.getSimpleName().toString());
      current = current.getEnclosingElement();
    }
    return String.join("_", parts);
  }

  private static String capitalize(String value) {
    if (value.isEmpty()) {
      return value;
    }
    return Character.toUpperCase(value.charAt(0)) + value.substring(1);
  }

  private static final class EditorNode {
    String editorAccess;
    String path;
    String valueExpression;
    String nullCheck;
    String proxyAccess;
    String setterName;
    String setterType;
  }

  private static final class ListBinding {
    String fieldAccess;
    String getterAccess;
    String nullCheck;
    String path;
    String elementType;
    String editorType;
    String displayHelper;
    String flushHelper;
    List<Binding> displayBindings;
    List<Binding> flushBindings;
  }

  private static final class CompositeBinding {
    String fieldAccess;
    String getterAccess;
    String proxyAccess;
    String nullCheck;
    String path;
    String valueType;
    String editorType;
    String mapField;
    String displayHelper;
    String flushHelper;
    boolean subValueAware;
    boolean writeBack;
    String setterName;
    String setterType;
    List<Binding> bindings;
  }

  private static final class ValueAwareBinding {
    String fieldAccess;
    String getterAccess;
    String nullCheck;
    String path;
  }

  private static final class Binding {
    String fieldAccess;
    String getterAccess;
    String proxyAccess;
    String nullCheck;
    String path;
    String setterName;
    String setterType;
  }

  private static final class Accessor {
    String getterName;
    TypeMirror getterType;
    String setterName;
    String setterType;
  }
}
