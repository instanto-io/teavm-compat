package com.google.web.bindery.requestfactory.shared;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Retention(RetentionPolicy.RUNTIME)
public @interface JsonRpcWireName {
  String value();

  String version() default "";
}
