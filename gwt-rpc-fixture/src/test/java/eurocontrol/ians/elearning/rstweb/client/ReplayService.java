package eurocontrol.ians.elearning.rstweb.client;

import com.google.gwt.user.client.rpc.RemoteService;
import com.google.gwt.user.client.rpc.RemoteServiceRelativePath;

/**
 * A copy of the real RSTWeb service interface, used only to exercise the deployed GWT 2.8 policy
 * file against a GWT 2.13.1 server.
 */
@RemoteServiceRelativePath("Replays")
public interface ReplayService extends RemoteService {
  String[] getReplays();
}
