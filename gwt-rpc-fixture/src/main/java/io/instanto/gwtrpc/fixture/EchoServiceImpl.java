package io.instanto.gwtrpc.fixture;

import com.google.gwt.user.server.rpc.RemoteServiceServlet;
import com.google.gwt.user.server.rpc.SerializationPolicy;
import javax.servlet.http.HttpServletRequest;

/**
 * A real GWT {@link RemoteServiceServlet} used to prove wire compatibility. It delegates to {@link
 * EchoServiceBean}. The only test-specific hook is the policy provider: a production deployment
 * loads the policy from its servlet context.
 */
public class EchoServiceImpl extends RemoteServiceServlet {

  private static final long serialVersionUID = 1L;

  private final transient SerializationPolicy policy;

  public EchoServiceImpl(SerializationPolicy policy) {
    super(new EchoServiceBean());
    this.policy = policy;
  }

  @Override
  protected SerializationPolicy doGetSerializationPolicy(
      HttpServletRequest request, String moduleBaseUrl, String strongName) {
    return policy;
  }
}
