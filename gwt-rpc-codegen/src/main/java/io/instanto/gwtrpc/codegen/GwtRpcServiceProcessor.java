package io.instanto.gwtrpc.codegen;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

/**
 * Generates non-reflective {@code TypeSerializer}s from existing GWT service interfaces.
 *
 * <p>The processor is triggered by {@code
 * com.google.gwt.user.client.rpc.RemoteServiceRelativePath}, so an existing GWT service needs no
 * new annotation. For every reachable DTO it emits a field serializer in the DTO's package, and for
 * each service it emits an installer:
 *
 * <pre>
 * EchoService_GwtRpcSerializers.register(registry);
 * </pre>
 *
 * <p>The generator deliberately does not read the serialization policy. The policy supplies type
 * signatures at runtime; code generation only needs the field layout. The policy and the Java
 * classes must therefore belong to the same deployment, exactly as they do for GWT itself.
 */
@SupportedAnnotationTypes(GwtRpcServiceProcessor.SERVICE_ANNOTATION)
@SupportedSourceVersion(SourceVersion.RELEASE_17)
public final class GwtRpcServiceProcessor extends AbstractProcessor {

  static final String SERVICE_ANNOTATION =
      "com.google.gwt.user.client.rpc.RemoteServiceRelativePath";
  private static final String GWT_TRANSIENT = "com.google.gwt.user.client.rpc.GwtTransient";
  private static final String SERIALIZER_PACKAGE = "io.instanto.gwtrpc.serializer";
  private static final String STREAM_PACKAGE = "io.instanto.gwtrpc.stream";

  private final Set<String> processedServices = new LinkedHashSet<>();

  @Override
  public synchronized void init(ProcessingEnvironment processingEnv) {
    super.init(processingEnv);
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
    if (roundEnv.processingOver()) {
      return false;
    }
    TypeElement annotation = processingEnv.getElementUtils().getTypeElement(SERVICE_ANNOTATION);
    if (annotation == null) {
      return false;
    }
    for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
      if (element.getKind() != ElementKind.INTERFACE) {
        continue;
      }
      TypeElement service = (TypeElement) element;
      String binaryName = processingEnv.getElementUtils().getBinaryName(service).toString();
      if (!processedServices.add(binaryName)) {
        continue;
      }
      new ServiceGenerator(processingEnv, service).generate();
    }
    return false;
  }

  private static final class ServiceGenerator {

    private final ProcessingEnvironment env;
    private final Elements elements;
    private final Types types;
    private final TypeElement service;
    private final String relativePath;

    private final Map<String, TypeElement> classes = new LinkedHashMap<>();
    private final Map<String, TypeElement> enums = new LinkedHashMap<>();
    private final Map<String, ArrayType> objectArrays = new LinkedHashMap<>();
    private final Map<String, TypeElement> standardExceptions = new LinkedHashMap<>();
    private final Set<String> visited = new LinkedHashSet<>();
    private final Set<String> warnedFields = new HashSet<>();
    private final Set<String> warnedTypes = new HashSet<>();

    ServiceGenerator(ProcessingEnvironment env, TypeElement service) {
      this.env = env;
      this.elements = env.getElementUtils();
      this.types = env.getTypeUtils();
      this.service = service;
      this.relativePath = relativePath(service);
    }

    void generate() {
      for (ExecutableElement method : ElementFilter.methodsIn(service.getEnclosedElements())) {
        if (method.getModifiers().contains(Modifier.STATIC)
            || method.getModifiers().contains(Modifier.DEFAULT)) {
          continue;
        }
        collect(method.getReturnType());
        for (VariableElement parameter : method.getParameters()) {
          collect(parameter.asType());
        }
        for (TypeMirror thrown : method.getThrownTypes()) {
          collect(thrown);
        }
      }

      for (TypeElement type : classes.values()) {
        writeDtoSerializer(type);
      }
      writeInstaller();
      writeStub();
      writeAsyncAdapter();
    }

    // ------------------------------------------------------------------
    // Type discovery
    // ------------------------------------------------------------------

    private void collect(TypeMirror type) {
      if (type == null) {
        return;
      }
      String key = type.toString();
      if (!visited.add(key)) {
        return;
      }

      switch (type.getKind()) {
        case DECLARED:
          collectDeclared((DeclaredType) type);
          break;
        case ARRAY:
          collectArray((ArrayType) type);
          break;
        case TYPEVAR:
        case WILDCARD:
          collect(
              type.getKind() == TypeKind.TYPEVAR
                  ? types.erasure(type)
                  : ((javax.lang.model.type.WildcardType) type).getExtendsBound());
          break;
        default:
          break;
      }
    }

    private void collectDeclared(DeclaredType declared) {
      TypeElement type = (TypeElement) declared.asElement();
      for (TypeMirror argument : declared.getTypeArguments()) {
        collect(argument);
      }

      String qualifiedName = type.getQualifiedName().toString();
      if (isThrowable(type)) {
        if (qualifiedName.startsWith("java.")) {
          standardExceptions.put(qualifiedName, type);
        } else {
          env.getMessager()
              .printMessage(
                  Diagnostic.Kind.WARNING,
                  "Custom exception "
                      + qualifiedName
                      + " needs a hand-written ThrowableSerializer; code generation skipped it",
                  service);
        }
        return;
      }
      if (isBuiltin(type)) {
        if (!supportedBuiltin(type) && warnedTypes.add(qualifiedName)) {
          env.getMessager()
              .printMessage(
                  Diagnostic.Kind.WARNING,
                  "Type "
                      + qualifiedName
                      + " has no built-in GWT-RPC serializer; register a custom serializer or"
                      + " change the DTO field type",
                  service);
        }
        return;
      }
      if (type.getKind() == ElementKind.ENUM) {
        enums.put(qualifiedName, type);
        return;
      }
      if (type.getKind() != ElementKind.CLASS) {
        return;
      }

      String binaryName = elements.getBinaryName(type).toString();
      if (classes.put(binaryName, type) == null) {
        TypeMirror superclass = type.getSuperclass();
        if (superclass.getKind() == TypeKind.DECLARED) {
          TypeElement superType = (TypeElement) ((DeclaredType) superclass).asElement();
          if (!superType.getQualifiedName().contentEquals("java.lang.Object")
              && !isBuiltin(superType)) {
            collect(superclass);
          }
        }
        for (VariableElement field : serializableFields(type)) {
          collect(field.asType());
        }
      }
    }

    private void collectArray(ArrayType array) {
      TypeMirror component = array.getComponentType();
      collect(component);
      if (component.getKind().isPrimitive()) {
        return;
      }
      if (component.getKind() == TypeKind.DECLARED) {
        TypeElement element = (TypeElement) ((DeclaredType) component).asElement();
        String name = element.getQualifiedName().toString();
        if (name.equals("java.lang.String") || name.equals("java.lang.Object")) {
          return;
        }
      }
      // Any other reference array is written as an object array: each element
      // is a full object value. GWT only special-cases String[] and Object[].
      objectArrays.put(arrayTypeName(array), array);
    }

    private boolean isBuiltin(TypeElement type) {
      String name = type.getQualifiedName().toString();
      if (name.startsWith("java.") || name.startsWith("javax.")) {
        return true;
      }
      return name.startsWith("com.google.gwt.")
          || name.startsWith("com.google.web.bindery.")
          || name.startsWith("org.gwtproject.");
    }

    private boolean isThrowable(TypeElement type) {
      TypeMirror current = type.asType();
      while (current != null && current.getKind() == TypeKind.DECLARED) {
        TypeElement element = (TypeElement) ((DeclaredType) current).asElement();
        if (element.getQualifiedName().contentEquals("java.lang.Throwable")) {
          return true;
        }
        current = element.getSuperclass();
      }
      return false;
    }

    private List<VariableElement> serializableFields(TypeElement type) {
      List<VariableElement> fields = new ArrayList<>();
      for (VariableElement field : ElementFilter.fieldsIn(type.getEnclosedElements())) {
        Set<Modifier> modifiers = field.getModifiers();
        if (modifiers.contains(Modifier.STATIC)
            || modifiers.contains(Modifier.TRANSIENT)
            || field.getSimpleName().toString().startsWith("$")) {
          continue;
        }
        if (hasAnnotation(field, GWT_TRANSIENT)) {
          continue;
        }
        if (modifiers.contains(Modifier.FINAL)) {
          // GWT's default serialization policy omits final fields (@FinalFields, false). TeaVM
          // cannot assign a final field after construction without reflection, so make the
          // omission visible: a policy with @FinalFields, true needs a hand-written serializer.
          String key = type.getQualifiedName() + "#" + field.getSimpleName();
          if (warnedFields.add(key)) {
            env.getMessager()
                .printMessage(
                    Diagnostic.Kind.WARNING,
                    "Final field "
                        + type.getQualifiedName()
                        + "."
                        + field.getSimpleName()
                        + " is not serialized; a policy with @FinalFields, true needs a"
                        + " hand-written serializer",
                    type);
          }
          continue;
        }
        fields.add(field);
      }
      fields.sort(Comparator.comparing(field -> field.getSimpleName().toString()));
      return fields;
    }

    /**
     * JDK types with a serializer in {@code BuiltinSerializers}, plus the collection interfaces
     * whose fields are written by their runtime concrete type.
     */
    private static boolean supportedBuiltin(TypeElement type) {
      return switch (type.getQualifiedName().toString()) {
        case "java.lang.Object",
            "java.lang.Number",
            "java.lang.String",
            "java.lang.Boolean",
            "java.lang.Byte",
            "java.lang.Character",
            "java.lang.Double",
            "java.lang.Float",
            "java.lang.Integer",
            "java.lang.Long",
            "java.lang.Short",
            "java.util.Date",
            "java.util.Collection",
            "java.util.List",
            "java.util.Set",
            "java.util.Map",
            "java.util.Iterable",
            "java.util.ArrayList",
            "java.util.LinkedList",
            "java.util.HashSet",
            "java.util.LinkedHashSet",
            "java.util.TreeSet",
            "java.util.HashMap",
            "java.util.LinkedHashMap",
            "java.util.TreeMap" ->
            true;
        default -> false;
      };
    }

    private boolean hasAnnotation(Element element, String annotationName) {
      for (javax.lang.model.element.AnnotationMirror mirror : element.getAnnotationMirrors()) {
        TypeElement annotationType = (TypeElement) mirror.getAnnotationType().asElement();
        if (annotationType.getQualifiedName().contentEquals(annotationName)) {
          return true;
        }
      }
      return false;
    }

    // ------------------------------------------------------------------
    // DTO serializer generation
    // ------------------------------------------------------------------

    private void writeDtoSerializer(TypeElement type) {
      String packageName = packageName(type);
      String className = serializerSimpleName(type);
      TypeMirror superclass = type.getSuperclass();
      TypeElement superType =
          superclass.getKind() == TypeKind.DECLARED
              ? (TypeElement) ((DeclaredType) superclass).asElement()
              : null;
      boolean hasGeneratedSuper =
          superType != null && classes.containsKey(elements.getBinaryName(superType).toString());

      String sourceType = type.getQualifiedName().toString();
      StringBuilder out = new StringBuilder();
      if (!packageName.isEmpty()) {
        out.append("package ").append(packageName).append(";\n\n");
      }
      out.append("// Generated by gwt-rpc-codegen. Do not edit.\n");
      out.append("@SuppressWarnings(\"unchecked\")\n");
      out.append("public final class ")
          .append(className)
          .append(" implements ")
          .append(SERIALIZER_PACKAGE)
          .append(".TypeSerializer<")
          .append(sourceType)
          .append("> {\n\n");
      out.append("  @Override\n");
      out.append("  public String typeName() {\n");
      out.append("    return \"").append(binaryName(type)).append("\";\n");
      out.append("  }\n\n");
      out.append("  @Override\n");
      out.append("  public ")
          .append(sourceType)
          .append(" instantiate(")
          .append(STREAM_PACKAGE)
          .append(".SerializationStreamReader reader) {\n");
      out.append("    return new ").append(sourceType).append("();\n");
      out.append("  }\n\n");
      out.append("  @Override\n");
      out.append("  public void serialize(")
          .append(STREAM_PACKAGE)
          .append(".SerializationStreamWriter writer, ")
          .append(sourceType)
          .append(" instance) {\n");
      out.append("    serializeFields(writer, instance);\n");
      out.append("  }\n\n");
      out.append("  @Override\n");
      out.append("  public void deserialize(")
          .append(STREAM_PACKAGE)
          .append(".SerializationStreamReader reader, ")
          .append(sourceType)
          .append(" instance) {\n");
      out.append("    deserializeFields(reader, instance);\n");
      out.append("  }\n\n");

      out.append("  public static void serializeFields(")
          .append(STREAM_PACKAGE)
          .append(".SerializationStreamWriter writer, ")
          .append(sourceType)
          .append(" instance) {\n");
      for (VariableElement field : serializableFields(type)) {
        FieldAccess access = new FieldAccess(type, field);
        String value = access.readExpression();
        String statement = writeStatement(field.asType(), value);
        out.append("    ").append(statement).append("\n");
      }
      if (hasGeneratedSuper) {
        out.append("    ")
            .append(serializerQualifiedName(superType))
            .append(".serializeFields(writer, instance);\n");
      }
      out.append("  }\n\n");

      out.append("  public static void deserializeFields(")
          .append(STREAM_PACKAGE)
          .append(".SerializationStreamReader reader, ")
          .append(sourceType)
          .append(" instance) {\n");
      for (VariableElement field : serializableFields(type)) {
        FieldAccess access = new FieldAccess(type, field);
        String read = readExpression(field.asType());
        out.append("    ").append(access.assign(read)).append("\n");
      }
      if (hasGeneratedSuper) {
        out.append("    ")
            .append(serializerQualifiedName(superType))
            .append(".deserializeFields(reader, instance);\n");
      }
      out.append("  }\n");
      out.append("}\n");

      write(packageName, className, out, type);
    }

    // ------------------------------------------------------------------
    // Installer generation
    // ------------------------------------------------------------------

    private void writeInstaller() {
      String packageName = packageName(service);
      String className = flattenedSimpleName(service) + "_GwtRpcSerializers";
      String registryType = SERIALIZER_PACKAGE + ".SerializationRegistry";

      StringBuilder out = new StringBuilder();
      if (!packageName.isEmpty()) {
        out.append("package ").append(packageName).append(";\n\n");
      }
      out.append("// Generated by gwt-rpc-codegen. Do not edit.\n");
      out.append("public final class ").append(className).append(" {\n\n");
      out.append("  private ").append(className).append("() {\n");
      out.append("  }\n\n");
      out.append("  public static void register(").append(registryType).append(" registry) {\n");
      for (TypeElement type : classes.values()) {
        out.append("    if (!registry.knows(\"").append(binaryName(type)).append("\")) {\n");
        out.append("      registry.register(new ")
            .append(serializerQualifiedName(type))
            .append("());\n");
        out.append("    }\n");
      }
      for (TypeElement type : enums.values()) {
        String sourceType = type.getQualifiedName().toString();
        String binary = binaryName(type);
        out.append("    if (!registry.knows(\"").append(binary).append("\")) {\n");
        out.append("      registry.register(new ")
            .append(SERIALIZER_PACKAGE)
            .append(".EnumSerializer<>(\"")
            .append(binary)
            .append("\", ")
            .append(sourceType)
            .append(".values()));\n");
        out.append("    }\n");
      }
      for (Map.Entry<String, ArrayType> entry : objectArrays.entrySet()) {
        String arrayName = entry.getKey();
        String componentSource = entry.getValue().getComponentType().toString();
        out.append("    if (!registry.knows(\"").append(arrayName).append("\")) {\n");
        out.append("      registry.register(new ")
            .append(SERIALIZER_PACKAGE)
            .append(".BuiltinSerializers.ObjectArraySerializer(\"")
            .append(arrayName)
            .append("\", ")
            .append(componentSource)
            .append("[]::new));\n");
        out.append("    }\n");
      }
      for (TypeElement type : standardExceptions.values()) {
        String sourceType = type.getQualifiedName().toString();
        String binary = binaryName(type);
        out.append("    if (!registry.knows(\"").append(binary).append("\")) {\n");
        out.append("      registry.register(new ")
            .append(SERIALIZER_PACKAGE)
            .append(".ThrowableSerializer<")
            .append(sourceType)
            .append(">(\"")
            .append(binary)
            .append("\", message -> new ")
            .append(sourceType)
            .append("(message)));\n");
        out.append("    }\n");
      }
      out.append("  }\n");
      out.append("}\n");

      write(packageName, className, out, service);
    }

    // ------------------------------------------------------------------
    // Typed async stub generation
    // ------------------------------------------------------------------

    private void writeStub() {
      String packageName = packageName(service);
      String className = flattenedSimpleName(service) + "_GwtRpcStub";
      String serviceBinary = binaryName(service);
      String serializers = flattenedSimpleName(service) + "_GwtRpcSerializers";

      StringBuilder out = new StringBuilder();
      if (!packageName.isEmpty()) {
        out.append("package ").append(packageName).append(";\n\n");
      }
      out.append("// Generated by gwt-rpc-codegen. Do not edit.\n");
      out.append("@SuppressWarnings(\"unchecked\")\n");
      out.append("public final class ").append(className).append(" {\n\n");
      out.append("  private final io.instanto.gwtrpc.GwtRpcAsyncClient client;\n\n");
      out.append("  public ")
          .append(className)
          .append("(io.instanto.gwtrpc.GwtRpcAsyncClient client) {\n");
      out.append("    this.client = client;\n");
      out.append("    ").append(serializers).append(".register(client.endpoint().registry());\n");
      out.append("  }\n");

      for (ExecutableElement method : ElementFilter.methodsIn(service.getEnclosedElements())) {
        if (method.getModifiers().contains(Modifier.STATIC)
            || method.getModifiers().contains(Modifier.DEFAULT)) {
          continue;
        }
        writeStubMethod(out, method, serviceBinary);
      }

      out.append("}\n");
      write(packageName, className, out, service);
    }

    private void writeStubMethod(
        StringBuilder out, ExecutableElement method, String serviceBinary) {
      TypeMirror returnType = method.getReturnType();
      String callbackType =
          returnType.getKind() == TypeKind.VOID ? "java.lang.Void" : boxedTypeName(returnType);
      List<? extends VariableElement> parameters = method.getParameters();

      out.append("\n  public void ").append(method.getSimpleName()).append('(');
      for (int i = 0; i < parameters.size(); i++) {
        if (i > 0) {
          out.append(", ");
        }
        out.append(parameters.get(i).asType()).append(" arg").append(i);
      }
      if (!parameters.isEmpty()) {
        out.append(", ");
      }
      out.append("io.instanto.gwtrpc.RpcCallback<").append(callbackType).append("> callback) {\n");

      out.append(
          "    io.instanto.gwtrpc.stream.SerializationStreamWriter request = client.newRequest();\n");
      out.append("    request.beginCall(\"")
          .append(serviceBinary)
          .append("\", \"")
          .append(method.getSimpleName())
          .append('"');
      for (VariableElement parameter : parameters) {
        out.append(", \"").append(wireTypeName(parameter.asType())).append('"');
      }
      out.append(");\n");
      for (int i = 0; i < parameters.size(); i++) {
        out.append("    ")
            .append(
                writeStatement(parameters.get(i).asType(), "arg" + i)
                    .replace("writer.", "request."))
            .append('\n');
      }
      out.append("    client.invoke(\"")
          .append(javaString(relativePath))
          .append("\", request, new io.instanto.gwtrpc.RpcCallback<")
          .append("io.instanto.gwtrpc.stream.SerializationStreamReader>() {\n");
      out.append("      @Override\n");
      out.append(
          "      public void onSuccess(io.instanto.gwtrpc.stream.SerializationStreamReader response) {\n");
      if (returnType.getKind() == TypeKind.VOID) {
        out.append("        callback.onSuccess(null);\n");
      } else {
        out.append("        callback.onSuccess(")
            .append(readExpression(returnType).replace("reader.", "response."))
            .append(");\n");
      }
      out.append("      }\n\n");
      out.append("      @Override\n");
      out.append("      public void onFailure(Throwable failure) {\n");
      out.append("        callback.onFailure(failure);\n");
      out.append("      }\n");
      out.append("    });\n");
      out.append("  }\n");
    }

    private static final String ASYNC_CALLBACK = "com.google.gwt.user.client.rpc.AsyncCallback";

    private void writeAsyncAdapter() {
      TypeElement asyncService = elements.getTypeElement(service.getQualifiedName() + "Async");
      if (asyncService == null) {
        return;
      }
      String packageName = packageName(service);
      String className = flattenedSimpleName(service) + "_AsyncAdapter";
      String asyncSource = asyncService.getQualifiedName().toString();
      String stubType = flattenedSimpleName(service) + "_GwtRpcStub";

      StringBuilder out = new StringBuilder();
      if (!packageName.isEmpty()) {
        out.append("package ").append(packageName).append(";\n\n");
      }
      out.append("// Generated by gwt-rpc-codegen. Do not edit.\n");
      out.append("@SuppressWarnings(\"unchecked\")\n");
      out.append("public final class ")
          .append(className)
          .append(" implements ")
          .append(asyncSource)
          .append(" {\n\n");
      out.append("  private final ").append(stubType).append(" stub;\n\n");
      out.append("  public ")
          .append(className)
          .append("(io.instanto.gwtrpc.GwtRpcAsyncClient client) {\n");
      out.append("    this.stub = new ").append(stubType).append("(client);\n");
      out.append("  }\n");

      for (ExecutableElement method : ElementFilter.methodsIn(asyncService.getEnclosedElements())) {
        if (method.getModifiers().contains(Modifier.STATIC)
            || method.getModifiers().contains(Modifier.DEFAULT)) {
          continue;
        }
        List<? extends VariableElement> parameters = method.getParameters();
        if (parameters.isEmpty()) {
          continue;
        }
        TypeMirror last = parameters.get(parameters.size() - 1).asType();
        if (!isAsyncCallback(last)) {
          continue;
        }
        TypeMirror resultType = ((DeclaredType) last).getTypeArguments().get(0);
        writeAsyncAdapterMethod(out, method, parameters, resultType);
      }

      out.append("}\n");
      write(packageName, className, out, service);
    }

    private void writeAsyncAdapterMethod(
        StringBuilder out,
        ExecutableElement method,
        List<? extends VariableElement> parameters,
        TypeMirror resultType) {
      out.append("\n  @Override\n");
      out.append("  public void ").append(method.getSimpleName()).append('(');
      for (int i = 0; i < parameters.size(); i++) {
        if (i > 0) {
          out.append(", ");
        }
        out.append(parameters.get(i).asType()).append(" arg").append(i);
      }
      out.append(") {\n");
      out.append("    stub.").append(method.getSimpleName()).append('(');
      for (int i = 0; i < parameters.size() - 1; i++) {
        out.append("arg").append(i).append(", ");
      }
      out.append("new io.instanto.gwtrpc.RpcCallback<").append(resultType).append(">() {\n");
      out.append("      @Override\n");
      out.append("      public void onSuccess(").append(resultType).append(" value) {\n");
      out.append("        arg").append(parameters.size() - 1).append(".onSuccess(value);\n");
      out.append("      }\n\n");
      out.append("      @Override\n");
      out.append("      public void onFailure(Throwable failure) {\n");
      out.append("        arg").append(parameters.size() - 1).append(".onFailure(failure);\n");
      out.append("      }\n");
      out.append("    });\n");
      out.append("  }\n");
    }

    private boolean isAsyncCallback(TypeMirror type) {
      return type.getKind() == TypeKind.DECLARED
          && ((TypeElement) ((DeclaredType) type).asElement())
              .getQualifiedName()
              .contentEquals(ASYNC_CALLBACK);
    }

    private String boxedTypeName(TypeMirror type) {
      switch (type.getKind()) {
        case BOOLEAN:
          return "java.lang.Boolean";
        case BYTE:
          return "java.lang.Byte";
        case CHAR:
          return "java.lang.Character";
        case DOUBLE:
          return "java.lang.Double";
        case FLOAT:
          return "java.lang.Float";
        case INT:
          return "java.lang.Integer";
        case LONG:
          return "java.lang.Long";
        case SHORT:
          return "java.lang.Short";
        default:
          return type.toString();
      }
    }

    private String wireTypeName(TypeMirror type) {
      if (type.getKind().isPrimitive()) {
        switch (type.getKind()) {
          case BOOLEAN:
            return "Z";
          case BYTE:
            return "B";
          case CHAR:
            return "C";
          case DOUBLE:
            return "D";
          case FLOAT:
            return "F";
          case INT:
            return "I";
          case LONG:
            return "J";
          case SHORT:
            return "S";
          default:
            throw new IllegalArgumentException("Not a primitive: " + type.getKind());
        }
      }
      if (type.getKind() == TypeKind.ARRAY) {
        return arrayTypeName((ArrayType) type);
      }
      if (type.getKind() == TypeKind.DECLARED) {
        return binaryName((TypeElement) ((DeclaredType) type).asElement());
      }
      if (type.getKind() == TypeKind.TYPEVAR) {
        return wireTypeName(types.erasure(type));
      }
      throw new IllegalArgumentException("Unsupported parameter type " + type);
    }

    private static String javaString(String value) {
      StringBuilder out = new StringBuilder();
      for (int i = 0; i < value.length(); i++) {
        char ch = value.charAt(i);
        switch (ch) {
          case '\\':
            out.append("\\\\");
            break;
          case '"':
            out.append("\\\"");
            break;
          case '\n':
            out.append("\\n");
            break;
          case '\r':
            out.append("\\r");
            break;
          case '\t':
            out.append("\\t");
            break;
          default:
            if (ch < 0x20) {
              out.append(String.format("\\u%04X", (int) ch));
            } else {
              out.append(ch);
            }
        }
      }
      return out.toString();
    }

    private String relativePath(TypeElement service) {
      for (javax.lang.model.element.AnnotationMirror mirror : service.getAnnotationMirrors()) {
        TypeElement annotation = (TypeElement) mirror.getAnnotationType().asElement();
        if (!annotation.getQualifiedName().contentEquals(SERVICE_ANNOTATION)) {
          continue;
        }
        for (Map.Entry<
                ? extends ExecutableElement, ? extends javax.lang.model.element.AnnotationValue>
            entry : mirror.getElementValues().entrySet()) {
          if (entry.getKey().getSimpleName().contentEquals("value")) {
            Object value = entry.getValue().getValue();
            return value == null ? "" : value.toString();
          }
        }
      }
      return "";
    }

    // ------------------------------------------------------------------
    // Expressions
    // ------------------------------------------------------------------

    private String writeStatement(TypeMirror type, String value) {
      if (type.getKind().isPrimitive()) {
        return "writer." + primitiveWriter(type.getKind()) + "(" + value + ");";
      }
      if (isString(type)) {
        return "writer.writeString(" + value + ");";
      }
      return "writer.writeObject(" + value + ");";
    }

    private String readExpression(TypeMirror type) {
      if (type.getKind().isPrimitive()) {
        return "reader." + primitiveReader(type.getKind()) + "()";
      }
      if (isString(type)) {
        return "reader.readString()";
      }
      // Generated serializers are not generic. Cast to the erased type so a
      // field declared as T or List<T> still compiles; the JVM/TeaVM field is
      // erased the same way.
      return "(" + types.erasure(type) + ") reader.readObject()";
    }

    private static String primitiveWriter(TypeKind kind) {
      switch (kind) {
        case BOOLEAN:
          return "writeBoolean";
        case BYTE:
          return "writeByte";
        case CHAR:
          return "writeChar";
        case DOUBLE:
          return "writeDouble";
        case FLOAT:
          return "writeFloat";
        case INT:
          return "writeInt";
        case LONG:
          return "writeLong";
        case SHORT:
          return "writeShort";
        default:
          throw new IllegalArgumentException("Not a primitive: " + kind);
      }
    }

    private static String primitiveReader(TypeKind kind) {
      switch (kind) {
        case BOOLEAN:
          return "readBoolean";
        case BYTE:
          return "readByte";
        case CHAR:
          return "readChar";
        case DOUBLE:
          return "readDouble";
        case FLOAT:
          return "readFloat";
        case INT:
          return "readInt";
        case LONG:
          return "readLong";
        case SHORT:
          return "readShort";
        default:
          throw new IllegalArgumentException("Not a primitive: " + kind);
      }
    }

    private boolean isString(TypeMirror type) {
      return type.getKind() == TypeKind.DECLARED
          && ((TypeElement) ((DeclaredType) type).asElement())
              .getQualifiedName()
              .contentEquals("java.lang.String");
    }

    // ------------------------------------------------------------------
    // Naming
    // ------------------------------------------------------------------

    private String binaryName(TypeElement type) {
      return elements.getBinaryName(type).toString();
    }

    private String arrayTypeName(ArrayType array) {
      TypeMirror component = array.getComponentType();
      if (component.getKind() == TypeKind.ARRAY) {
        return "[" + arrayTypeName((ArrayType) component);
      }
      if (component.getKind().isPrimitive()) {
        switch (component.getKind()) {
          case BOOLEAN:
            return "[Z";
          case BYTE:
            return "[B";
          case CHAR:
            return "[C";
          case DOUBLE:
            return "[D";
          case FLOAT:
            return "[F";
          case INT:
            return "[I";
          case LONG:
            return "[J";
          case SHORT:
            return "[S";
          default:
            throw new IllegalArgumentException("Not a primitive: " + component.getKind());
        }
      }
      TypeElement element = (TypeElement) ((DeclaredType) component).asElement();
      return "[L" + binaryName(element) + ";";
    }

    private String serializerSimpleName(TypeElement type) {
      return flattenedSimpleName(type) + "_GwtRpcSerializer";
    }

    private String flattenedSimpleName(TypeElement type) {
      List<String> parts = new ArrayList<>();
      Element current = type;
      while (current instanceof TypeElement) {
        parts.add(0, current.getSimpleName().toString());
        current = current.getEnclosingElement();
      }
      return String.join("_", parts);
    }

    private String serializerQualifiedName(TypeElement type) {
      String packageName = packageName(type);
      return (packageName.isEmpty() ? "" : packageName + ".") + serializerSimpleName(type);
    }

    private String packageName(TypeElement type) {
      PackageElement packageElement = elements.getPackageOf(type);
      return packageElement.isUnnamed() ? "" : packageElement.getQualifiedName().toString();
    }

    private void write(String packageName, String className, StringBuilder source, Element origin) {
      try {
        JavaFileObject file =
            env.getFiler()
                .createSourceFile(
                    packageName.isEmpty() ? className : packageName + "." + className, origin);
        try (Writer writer = file.openWriter()) {
          writer.write(source.toString());
        }
      } catch (IOException e) {
        env.getMessager()
            .printMessage(
                Diagnostic.Kind.ERROR,
                "Could not write " + className + ": " + e.getMessage(),
                origin);
      }
    }

    /** Field access through a public/package field or a bean getter/setter. */
    private final class FieldAccess {

      private final VariableElement field;
      private final ExecutableElement getter;
      private final ExecutableElement setter;

      FieldAccess(TypeElement owner, VariableElement field) {
        this.field = field;
        Set<Modifier> modifiers = field.getModifiers();
        String name = field.getSimpleName().toString();
        boolean directlyAccessible = !modifiers.contains(Modifier.PRIVATE);
        if (directlyAccessible) {
          getter = null;
          setter = null;
          return;
        }

        String capitalized = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        ExecutableElement foundGetter = null;
        ExecutableElement foundSetter = null;
        for (ExecutableElement method : ElementFilter.methodsIn(owner.getEnclosedElements())) {
          if (!method.getModifiers().contains(Modifier.PUBLIC)
              || method.getModifiers().contains(Modifier.STATIC)) {
            continue;
          }
          String methodName = method.getSimpleName().toString();
          if (method.getParameters().isEmpty()
              && (methodName.equals("get" + capitalized)
                  || methodName.equals("is" + capitalized))) {
            foundGetter = method;
          }
          if (method.getParameters().size() == 1
              && methodName.equals("set" + capitalized)
              && types.isAssignable(field.asType(), method.getParameters().get(0).asType())) {
            foundSetter = method;
          }
        }
        if (foundGetter == null || foundSetter == null) {
          env.getMessager()
              .printMessage(
                  Diagnostic.Kind.ERROR,
                  "Field "
                      + owner.getQualifiedName()
                      + "."
                      + name
                      + " is not accessible; make it public/package-private or add a public"
                      + " getter and setter",
                  field);
        }
        this.getter = foundGetter;
        this.setter = foundSetter;
      }

      String readExpression() {
        String name = field.getSimpleName().toString();
        return getter == null ? "instance." + name : "instance." + getter.getSimpleName() + "()";
      }

      String assign(String value) {
        String name = field.getSimpleName().toString();
        if (setter == null) {
          return "instance." + name + " = " + value + ";";
        }
        return "instance." + setter.getSimpleName() + "(" + value + ");";
      }
    }
  }
}
