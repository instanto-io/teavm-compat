package com.instanto.requestfactory.sample;

import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.RequestFactory;
import com.google.web.bindery.requestfactory.shared.ServiceName;
import java.util.List;

public interface TypedRequestFactory extends RequestFactory {

  @ServiceName("com.instanto.requestfactory.sample.domain.TypedService")
  interface TypedRequest extends RequestContext {

    Request<TypedProxy> getTyped();

    Request<List<AnimalProxy>> getAnimals();

    Request<Void> persist(TypedProxy entity);

    Request<Void> reset();

    Request<Void> fail(String message);
  }

  TypedRequest typedRequest();
}
