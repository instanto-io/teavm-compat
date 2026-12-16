package io.instanto.gwtrpc.stream;

import io.instanto.gwtrpc.SerializationException;

/**
 * A request the server cannot read: wrong version, unknown flags or a malformed body. A GWT server
 * answers it with an {@code IncompatibleRemoteServiceException}.
 */
public class IncompatibleStreamException extends SerializationException {

  private static final long serialVersionUID = 1L;

  public IncompatibleStreamException(String message) {
    super(message);
  }
}
