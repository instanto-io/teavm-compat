package io.instanto.requestfactory.demo;

import java.io.IOException;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletResponse;

/** Forces phones and browsers to revalidate the TeaVM output after a rebuild. */
public final class NoCacheFilter implements Filter {

  @Override
  public void init(FilterConfig filterConfig) {}

  @Override
  public void destroy() {}

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    HttpServletResponse http = (HttpServletResponse) response;
    http.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
    http.setHeader("Pragma", "no-cache");
    http.setDateHeader("Expires", 0);
    chain.doFilter(request, response);
  }
}
