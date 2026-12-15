package io.instanto.gwtrpc.requestfactory;

import com.google.web.bindery.requestfactory.shared.Request;
import com.google.web.bindery.requestfactory.shared.RequestContext;
import com.google.web.bindery.requestfactory.shared.Service;

/**
 * Probe context using plain operation names so the spike can test the RequestFactory envelope
 * before operation-key generation is added.
 */
@Service(EchoDomainService.class)
public interface EchoRequestContext extends RequestContext {

  Request<String> hello(String name);

  Request<Integer> add(int left, int right);
}
