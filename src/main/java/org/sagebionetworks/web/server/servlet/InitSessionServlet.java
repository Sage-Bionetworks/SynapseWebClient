package org.sagebionetworks.web.server.servlet;

import static org.sagebionetworks.web.client.cookie.CookieKeys.USER_LOGIN_TOKEN;

import com.google.gwt.safehtml.shared.SimpleHtmlSanitizer;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import org.apache.commons.io.IOUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.sagebionetworks.schema.adapter.JSONObjectAdapter;
import org.sagebionetworks.schema.adapter.org.json.JSONObjectAdapterImpl;
import org.sagebionetworks.web.shared.AccessTokenWrapper;
import org.sagebionetworks.web.shared.PreviewHosts;
import org.sagebionetworks.web.shared.WebConstants;

/**
 * Servlet for setting the session token HttpOnly cookie.
 */
public class InitSessionServlet extends HttpServlet {

  public static final String EMPTY_JSON = "{}";
  public static final String JSON_CONTENT_TYPE = "application/json";
  private static Log log = LogFactory.getLog(InitSessionServlet.class);
  public static final String ROOT_PATH = "/";
  public static final String SYNAPSE_ORG = "synapse.org";
  private static final long serialVersionUID = 1L;
  protected static final ThreadLocal<HttpServletRequest> perThreadRequest =
    new ThreadLocal<HttpServletRequest>();
  // backend expires this token after a day, so this cookie should never last this long (10 days)
  public static final int DEFAULT_COOKIE_EXPIRATION = 60 * 60 * 24 * 10;
  private SynapseProvider synapseProvider = new SynapseProviderImpl();

  public void setSynapseProvider(SynapseProvider synapseProvider) {
    this.synapseProvider = synapseProvider;
  }

  @Override
  protected void service(HttpServletRequest arg0, HttpServletResponse arg1)
    throws ServletException, IOException {
    InitSessionServlet.perThreadRequest.set(arg0);
    super.service(arg0, arg1);
  }

  @Override
  public void service(ServletRequest arg0, ServletResponse arg1)
    throws ServletException, IOException {
    super.service(arg0, arg1);
  }

  public static Cookie getNewAccessTokenCookie(
    String accessToken,
    String requestScheme,
    String requestServerName
  ) {
    Cookie cookie = new Cookie(USER_LOGIN_TOKEN, accessToken);

    if (!WebConstants.EXPIRE_SESSION_TOKEN.equals(accessToken)) {
      cookie.setMaxAge(DEFAULT_COOKIE_EXPIRATION);
    } else {
      cookie.setMaxAge(0);
    }
    boolean isSecure = "https".equals(requestScheme.toLowerCase());
    cookie.setSecure(isSecure);
    cookie.setHttpOnly(true);
    cookie.setPath(ROOT_PATH);

    String domain = requestServerName;
    String lowerCaseDomain = domain.toLowerCase();
    // A preview's session must never reach other synapse.org sites, so its cookie stays host-only
    if (
      lowerCaseDomain.contains("." + SYNAPSE_ORG) &&
      !PreviewHosts.isPreviewHost(domain)
    ) {
      cookie.setDomain(SYNAPSE_ORG);
    }
    return cookie;
  }

  @Override
  public void doPost(
    final HttpServletRequest request,
    HttpServletResponse response
  ) throws ServletException, IOException {
    // return the Set-Cookie response with the access token
    try {
      String sessionJson = IOUtils.toString(request.getReader());
      JSONObjectAdapter adapter = new JSONObjectAdapterImpl(sessionJson);
      AccessTokenWrapper s = new AccessTokenWrapper(adapter);
      String accessToken = s.getToken();
      if (accessToken == null || accessToken.isEmpty()) {
        accessToken = WebConstants.EXPIRE_SESSION_TOKEN;
      }
      Cookie cookie = getNewAccessTokenCookie(
        accessToken,
        request.getScheme(),
        request.getServerName()
      );
      response.addCookie(cookie);
      response.setContentType(JSON_CONTENT_TYPE);
      PrintWriter out = response.getWriter();
      out.print(EMPTY_JSON);
      out.flush();
    } catch (Exception e) {
      log.error(e);
      e.printStackTrace();
      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      response
        .getOutputStream()
        .write(("Invalid session token - " + e.getMessage()).getBytes("UTF-8"));
      response.getOutputStream().flush();
    }
  }

  /**
   * Unit test uses this to provide a mock token provider
   *
   * @param tokenProvider
   */
  public void setTokenProvider(TokenProvider tokenProvider) {
    this.tokenProvider = tokenProvider;
  }

  private TokenProvider tokenProvider = new TokenProvider() {
    @Override
    public String getToken() {
      return UserDataProvider.getThreadLocalUserToken(
        InitSessionServlet.perThreadRequest.get()
      );
    }
  };

  public String getToken(final HttpServletRequest request) {
    return tokenProvider.getToken();
  }

  @Override
  public void doGet(HttpServletRequest request, HttpServletResponse response)
    throws ServletException, IOException {
    // instruct not to cache
    response.setHeader(
      WebConstants.CACHE_CONTROL_KEY,
      WebConstants.CACHE_CONTROL_VALUE_NO_CACHE
    ); // Set standard HTTP/1.1 no-cache headers.
    response.setHeader(WebConstants.PRAGMA_KEY, WebConstants.NO_CACHE_VALUE); // Set standard HTTP/1.0 no-cache header.
    response.setDateHeader(WebConstants.EXPIRES_KEY, 0L); // Proxy

    String token = getToken(request);
    response.setContentType(WebConstants.TEXT_PLAIN_CHARSET_UTF8);
    if (token != null) {
      token = SimpleHtmlSanitizer.sanitizeHtml(token).asString(); // The token should not be HTML, but just in case (SWC-5504)
      response.setHeader(
        WebConstants.CONTENT_TYPE_OPTIONS,
        WebConstants.NOSNIFF
      );
      response.setStatus(HttpServletResponse.SC_OK);
      response.getOutputStream().write(token.getBytes("UTF-8"));
    } else {
      response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
      response.getOutputStream().write("token unavailable".getBytes("UTF-8"));
    }
    response.getOutputStream().flush();
  }
}
