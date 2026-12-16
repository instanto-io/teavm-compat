package io.instanto.gwtrpc.server;

import io.instanto.gwtrpc.stream.SerializationStreamWriter;

/** What a service method did: returned a value, threw a declared exception, or failed otherwise. */
public final class RpcOutcome {

  /** Writes a return value with the writer method that matches the declared return type. */
  public interface ValueWriter {
    void write(SerializationStreamWriter out);
  }

  private static final ValueWriter NOTHING = out -> {};

  private final ValueWriter value;
  private final Throwable thrown;
  private final boolean declared;

  private RpcOutcome(ValueWriter value, Throwable thrown, boolean declared) {
    this.value = value;
    this.thrown = thrown;
    this.declared = declared;
  }

  /** The method returned; {@code value} writes the result. */
  public static RpcOutcome returned(ValueWriter value) {
    return new RpcOutcome(value, null, false);
  }

  /** A {@code void} method returned. */
  public static RpcOutcome returnedVoid() {
    return new RpcOutcome(NOTHING, null, false);
  }

  /**
   * The method threw.
   *
   * @param declared whether the exception is an instance of a type in the method's {@code throws}
   *     clause; only those are sent to the client, as in GWT
   */
  public static RpcOutcome threw(Throwable thrown, boolean declared) {
    return new RpcOutcome(null, thrown, declared);
  }

  public boolean isReturn() {
    return thrown == null;
  }

  public ValueWriter value() {
    return value;
  }

  public Throwable thrown() {
    return thrown;
  }

  public boolean declared() {
    return declared;
  }
}
