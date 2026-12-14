package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.client.rpc.IsSerializable;
import java.util.Date;
import java.util.List;

/**
 * A DTO with the field shapes the spike needs: scalar, String, array, list, enum and Date.
 *
 * <p>Fields are public and non-final so GWT's classic field serializer can see them. A TeaVM client
 * uses a generated serializer instead of reflection.
 */
public class EchoResult implements IsSerializable {

  public EchoResult[] children;
  public int count;
  public Date created;
  public EchoKind kind;
  public EchoKind[] kinds;
  public String message;
  public List<String> notes;
  public Integer[] numbers;
  public String[] tags;

  public EchoResult() {}
}
