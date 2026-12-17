package io.instanto.requestfactory.runtime;

import com.google.web.bindery.requestfactory.shared.Receiver;
import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Runtime implementation of a generated RequestFactory {@link Request}. */
public class RfRequestBase<T> implements Request<T> {

  private final RfRuntime runtime;
  private final RequestContext context;
  private final String operation;
  private final List<Object> parameters;
  private final List<String> propertyRefs = new ArrayList<>();
  private final RfResultDecoder<T> decoder;

  private RfProxy rootProxy;
  private String writeOperation;
  private Receiver<? super T> receiver;

  public RfRequestBase(
      RfRuntime runtime,
      RequestContext context,
      String operation,
      List<Object> parameters,
      RfResultDecoder<T> decoder) {
    this.runtime = runtime;
    this.context = context;
    this.operation = operation;
    this.parameters = new ArrayList<>(parameters);
    this.decoder = decoder;
    if (context instanceof RfContextBase) {
      ((RfContextBase) context).enqueue(this);
    }
  }

  /** Marks this request as carrying the root and nested entity operations. */
  public RfRequestBase<T> withRootOperation(RfProxy proxy, String writeOperation) {
    this.rootProxy = proxy;
    this.writeOperation = writeOperation;
    return this;
  }

  @Override
  public void fire() {
    fire(
        new Receiver<T>() {
          @Override
          public void onSuccess(T response) {}
        });
  }

  @Override
  public void fire(Receiver<? super T> receiver) {
    this.receiver = receiver;
    if (context instanceof RfContextBase) {
      ((RfContextBase) context).flush();
    } else {
      new RfContextBase(runtime, null)
          .sendBatch(Collections.singletonList(this), Collections.emptyList(), null);
    }
  }

  @Override
  public RequestContext getRequestContext() {
    return context;
  }

  @Override
  public RequestContext to(Receiver<? super T> receiver) {
    // Only records the receiver. Sending happens when fire() or RequestContext.fire() is called;
    // flushing here would submit a partial request before the caller has finished building the
    // context.
    this.receiver = receiver;
    return context;
  }

  @Override
  public Request<T> with(String... refs) {
    for (String ref : refs) {
      propertyRefs.add(ref);
    }
    return this;
  }

  String operation() {
    return operation;
  }

  List<Object> parameters() {
    return parameters;
  }

  List<String> propertyRefs() {
    return propertyRefs;
  }

  RfResultDecoder<T> decoder() {
    return decoder;
  }

  Receiver<? super T> receiver() {
    return receiver;
  }

  RfProxy rootProxy() {
    return rootProxy;
  }

  String writeOperation() {
    return writeOperation;
  }
}
