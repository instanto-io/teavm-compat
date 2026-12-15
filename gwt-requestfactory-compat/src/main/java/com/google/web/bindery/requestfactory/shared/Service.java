package com.google.web.bindery.requestfactory.shared;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Service {
  Class<?> value();

  @SuppressWarnings("rawtypes")
  Class<? extends ServiceLocator> locator() default ServiceLocator.class;
}
