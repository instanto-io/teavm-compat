package eurocontrol.ians.elearning.rstweb.server;

import com.google.gwt.user.server.rpc.RemoteServiceServlet;
import com.google.gwt.user.server.rpc.SerializationPolicy;
import eurocontrol.ians.elearning.rstweb.client.ReplayService;
import javax.servlet.http.HttpServletRequest;

/** Test servlet that serves the real RSTWeb policy. */
public class ReplayServiceImpl extends RemoteServiceServlet implements ReplayService {

  private static final long serialVersionUID = 1L;

  private final transient SerializationPolicy policy;

  public ReplayServiceImpl(SerializationPolicy policy) {
    this.policy = policy;
  }

  @Override
  protected SerializationPolicy doGetSerializationPolicy(
      HttpServletRequest request, String moduleBaseUrl, String strongName) {
    return policy;
  }

  @Override
  public String[] getReplays() {
    return new String[] {"/scenarios/one.xml", "/scenarios/two.xml"};
  }
}
