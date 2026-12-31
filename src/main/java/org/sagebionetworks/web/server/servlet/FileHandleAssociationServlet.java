package org.sagebionetworks.web.server.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;
import org.sagebionetworks.client.SynapseClient;
import org.sagebionetworks.client.exceptions.SynapseException;
import org.sagebionetworks.repo.model.file.FileHandleAssociateType;
import org.sagebionetworks.repo.model.file.FileHandleAssociation;
import org.sagebionetworks.web.server.servlet.filter.GWTAllCacheFilter;
import org.sagebionetworks.web.shared.WebConstants;

/**
 * Handles file handler uploads.
 *
 * @author jay
 *
 */
public class FileHandleAssociationServlet extends HttpServlet {

  public static final String ERROR_PLACE = "Error:";
  private static final long serialVersionUID = 1L;
  private static final Logger logger = Logger.getLogger(
    FileHandleAssociationServlet.class.getName()
  );
  protected static final ThreadLocal<HttpServletRequest> perThreadRequest =
    new ThreadLocal<HttpServletRequest>();
  private SynapseProvider synapseProvider = new SynapseProviderImpl();
  public static final long CACHE_TIME_SECONDS = 30; // 30 seconds
  private TokenProvider tokenProvider = () ->
    UserDataProvider.getThreadLocalUserToken(
      FileHandleAssociationServlet.perThreadRequest.get()
    );
  private RequestHostProvider requestHostProvider = () ->
    UserDataProvider.getThreadLocalRequestHost(
      FileHandleAssociationServlet.perThreadRequest.get()
    );

  /**
   * Unit test can override this.
   */
  public void setSynapseProvider(SynapseProvider synapseProvider) {
    this.synapseProvider = synapseProvider;
  }

  /**
   * Unit test uses this to provide a mock token provider
   *
   * @param tokenProvider
   */
  public void setTokenProvider(TokenProvider tokenProvider) {
    this.tokenProvider = tokenProvider;
  }

  @Override
  protected void service(HttpServletRequest arg0, HttpServletResponse arg1)
    throws ServletException, IOException {
    FileHandleAssociationServlet.perThreadRequest.set(arg0);
    super.service(arg0, arg1);
  }

  @Override
  public void service(ServletRequest arg0, ServletResponse arg1)
    throws ServletException, IOException {
    super.service(arg0, arg1);
  }

  @Override
  public void doGet(HttpServletRequest request, HttpServletResponse response)
    throws ServletException, IOException {
    response.setHeader(
      WebConstants.CACHE_CONTROL_KEY,
      "max-age=" + CACHE_TIME_SECONDS
    );
    String token = getToken(request);
    SynapseClient client = createNewClient(token);

    String objectId = request.getParameter(
      WebConstants.ASSOCIATED_OBJECT_ID_PARAM_KEY
    );
    String objectType = request.getParameter(
      WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY
    );
    String fileHandleId = request.getParameter(
      WebConstants.FILE_HANDLE_ID_PARAM_KEY
    );

    try {
      if (fileHandleId != null && (objectId == null || objectType == null)) {
        // try to return the raw file handle (will work if user owns the file handle
        URL resolvedUrl = client.getFileHandleTemporaryUrl(fileHandleId);
        response.sendRedirect(resolvedUrl.toString());
      } else {
        FileHandleAssociation fha = new FileHandleAssociation();
        fha.setAssociateObjectId(objectId);
        fha.setAssociateObjectType(FileHandleAssociateType.valueOf(objectType));
        fha.setFileHandleId(fileHandleId);
        URL resolvedUrl = client.getFileURL(fha);
        if (
          FileHandleAssociateType.UserProfileAttachment.equals(
            fha.getAssociateObjectType()
          ) ||
          FileHandleAssociateType.TeamAttachment.equals(
            fha.getAssociateObjectType()
          )
        ) {
          // cache for a long time, and send the bytes back
          streamFile(
            resolvedUrl,
            "max-age=" + GWTAllCacheFilter.CACHE_TIME_SECONDS,
            response
          );
        } else if (
          FileHandleAssociateType.DataAccessRequestAttachment.equals(
            fha.getAssociateObjectType()
          )
        ) {
          // SWC-7960: Stream Data Access Request attachments (eDUCs, traditional DUCs, IRB
          // approvals, etc.) same-origin so an iframe preview isn't blocked by CORS on the S3 hop.
          // Attachments may contain identifying information; never store.
          streamFile(resolvedUrl, "no-store", response);
        } else {
          response.sendRedirect(resolvedUrl.toString());
        }
      }
    } catch (SynapseException e) {
      // redirect to error place with an entry
      response.sendRedirect(
        FileHandleAssociationServlet.getBaseUrl(request) +
        FileHandleAssociationServlet.ERROR_PLACE +
        URLEncoder.encode(e.getMessage())
      );
    }
  }

  /**
   * Sends the bytes of a user-uploaded file from the app's own origin. Only types on the inline
   * whitelist are displayed; everything else is forced to download. Answers 502 if the file can't be
   * read.
   */
  private static void streamFile(
    URL url,
    String cacheControl,
    HttpServletResponse response
  ) {
    try {
      URLConnection connection = url.openConnection();
      try (InputStream in = connection.getInputStream()) {
        String upstreamContentType = connection.getContentType();
        String inlineContentType = getInlineContentType(upstreamContentType);
        if (inlineContentType != null) {
          // The matched media type, not the upstream header
          response.setContentType(inlineContentType);
          response.setHeader("Content-Disposition", "inline");
        } else {
          if (upstreamContentType != null) {
            response.setContentType(upstreamContentType);
          }
          response.setHeader("Content-Disposition", "attachment");
        }
        response.setHeader(
          WebConstants.CONTENT_TYPE_OPTIONS,
          WebConstants.NOSNIFF
        );
        response.setHeader(WebConstants.CACHE_CONTROL_KEY, cacheControl);
        // Left open for the container to close, so a failed copy can still be answered with an error
        IOUtils.copy(in, response.getOutputStream());
      }
    } catch (IOException e) {
      // Not the exception's message: it can contain the presigned URL
      logger.log(
        Level.WARNING,
        "Could not stream a file from {0}: {1}",
        new Object[] { url.getHost(), e.getClass().getName() }
      );
      if (!response.isCommitted()) {
        response.resetBuffer();
        response.setHeader(WebConstants.CACHE_CONTROL_KEY, "no-store");
        response.setStatus(HttpServletResponse.SC_BAD_GATEWAY);
      }
    }
  }

  /**
   * Get the session token
   *
   * @param request
   * @return
   */
  public String getToken(final HttpServletRequest request) {
    return tokenProvider.getToken();
  }

  /**
   * Create a new Synapse client.
   *
   * @return
   */
  private SynapseClient createNewClient(String accessToken) {
    SynapseClient client = synapseProvider.createNewClient(
      requestHostProvider.getRequestHost()
    );
    if (accessToken != null) client.setBearerAuthorizationToken(accessToken);
    return client;
  }

  public static final String getBaseUrl(HttpServletRequest request) {
    StringBuffer url = request.getRequestURL();
    String uri = request.getRequestURI();
    String ctx = request.getContextPath();
    String base =
      url.substring(0, url.length() - uri.length() + ctx.length()) + "/";
    return base;
  }

  /**
   * The Content-Type to send when displaying user-uploaded content inline from the app's own origin,
   * or null if it must be forced to download. Only PDF and raster images are displayed inline: SVG,
   * HTML, XML and everything else could execute JS.
   *
   * @param contentType the file's Content-Type, which may have parameters
   * @return the media type, without parameters
   */
  public static String getInlineContentType(String contentType) {
    if (contentType == null) {
      return null;
    }
    String mediaType = contentType.split(";", 2)[0].trim().toLowerCase();
    switch (mediaType) {
      case "application/pdf":
      case "image/png":
      case "image/jpeg":
      case "image/gif":
      case "image/webp":
        return mediaType;
      default:
        return null;
    }
  }
}
