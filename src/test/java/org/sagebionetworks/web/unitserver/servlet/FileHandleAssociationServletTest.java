package org.sagebionetworks.web.unitserver.servlet;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.sagebionetworks.client.SynapseClient;
import org.sagebionetworks.client.exceptions.SynapseException;
import org.sagebionetworks.client.exceptions.SynapseForbiddenException;
import org.sagebionetworks.repo.model.file.FileHandleAssociateType;
import org.sagebionetworks.repo.model.file.FileHandleAssociation;
import org.sagebionetworks.schema.adapter.JSONObjectAdapterException;
import org.sagebionetworks.web.client.cookie.CookieKeys;
import org.sagebionetworks.web.server.servlet.FileHandleAssociationServlet;
import org.sagebionetworks.web.server.servlet.SynapseProvider;
import org.sagebionetworks.web.server.servlet.TokenProvider;
import org.sagebionetworks.web.server.servlet.filter.GWTAllCacheFilter;
import org.sagebionetworks.web.shared.WebConstants;
import org.sagebionetworks.web.unitserver.SynapseClientBaseTest;

public class FileHandleAssociationServletTest {

  private static final String FILE_URL =
    "https://s3.amazonaws.com/bucket/file?X-Amz-Signature=secret";

  @Mock
  HttpServletRequest mockRequest;

  @Mock
  HttpServletResponse mockResponse;

  @Mock
  SynapseProvider mockSynapseProvider;

  @Mock
  TokenProvider mockTokenProvider;

  @Mock
  SynapseClient mockSynapse;

  @Mock
  ServletOutputStream responseOutputStream;

  FileHandleAssociationServlet servlet;

  String objectId = "22";
  String objectType = FileHandleAssociateType.VerificationSubmission.toString();
  String fileHandleId = "333";
  String sessionToken = "fake";
  URL resolvedUrl, rawFileUrl;

  @Before
  public void setup()
    throws IOException, SynapseException, JSONObjectAdapterException {
    MockitoAnnotations.initMocks(this);
    servlet = new FileHandleAssociationServlet();

    when(mockSynapseProvider.createNewClient(any())).thenReturn(mockSynapse);

    resolvedUrl = new URL("http://localhost/file.png");
    when(mockSynapse.getFileURL(any(FileHandleAssociation.class)))
      .thenReturn(resolvedUrl);

    rawFileUrl = new URL("http://raw.file.url/");
    when(mockSynapse.getFileHandleTemporaryUrl(anyString()))
      .thenReturn(rawFileUrl);

    servlet.setSynapseProvider(mockSynapseProvider);
    servlet.setTokenProvider(mockTokenProvider);
    when(mockResponse.getOutputStream()).thenReturn(responseOutputStream);
    when(mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_ID_PARAM_KEY))
      .thenReturn(objectId);
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(objectType);
    when(mockRequest.getParameter(WebConstants.FILE_HANDLE_ID_PARAM_KEY))
      .thenReturn(fileHandleId);
    when(mockRequest.getRequestURL())
      .thenReturn(new StringBuffer("https://www.synapse.org/"));
    when(mockRequest.getRequestURI()).thenReturn("");
    when(mockRequest.getContextPath()).thenReturn("");
    when(mockTokenProvider.getToken()).thenReturn(sessionToken);
    Cookie[] cookies = {
      new Cookie(CookieKeys.USER_LOGIN_TOKEN, sessionToken),
    };
    when(mockRequest.getCookies()).thenReturn(cookies);

    SynapseClientBaseTest.setupTestEndpoints();
  }

  /** An HTTP response without a network connection */
  private static class StubConnection extends HttpURLConnection {

    private final int status;
    private final String contentType;
    private final byte[] contents;

    StubConnection(URL url, int status, String contentType, byte[] contents) {
      super(url);
      this.status = status;
      this.contentType = contentType;
      this.contents = contents;
    }

    @Override
    public void connect() {
      // No network connection to open
    }

    @Override
    public void disconnect() {
      // No network connection to close
    }

    @Override
    public boolean usingProxy() {
      return false;
    }

    @Override
    public int getResponseCode() {
      return status;
    }

    @Override
    public String getContentType() {
      return contentType;
    }

    @Override
    public InputStream getInputStream() {
      return new ByteArrayInputStream(contents);
    }
  }

  /**
   * Configure {@link #mockSynapse#getFileURL} to return the URL, and record the connections the
   * servlet opens to it.
   */
  private List<StubConnection> stubFileUrl(
    String url,
    int status,
    String contentType,
    byte[] contents
  ) throws Exception {
    List<StubConnection> connections = new ArrayList<>();
    URLStreamHandler handler = new URLStreamHandler() {
      @Override
      protected URLConnection openConnection(URL opened) {
        StubConnection connection = new StubConnection(
          opened,
          status,
          contentType,
          contents
        );
        connections.add(connection);
        return connection;
      }
    };
    when(mockSynapse.getFileURL(any(FileHandleAssociation.class)))
      .thenReturn(new URL(null, url, handler));
    return connections;
  }

  /**
   * Configure {@link #mockSynapse#getFileURL} to return the URL of a file with the given contents
   * and Content-Type. Also captures bytes written to {@link #responseOutputStream}.
   */
  private ByteArrayOutputStream stubStreamingUrlAndCaptureResponse(
    byte[] contents,
    String contentType
  ) throws Exception {
    stubFileUrl(FILE_URL, HttpServletResponse.SC_OK, contentType, contents);

    ByteArrayOutputStream captured = new ByteArrayOutputStream();
    doAnswer(invocation -> {
        byte[] buf = invocation.getArgument(0);
        int off = invocation.getArgument(1);
        int len = invocation.getArgument(2);
        captured.write(buf, off, len);
        return null;
      })
      .when(responseOutputStream)
      .write(any(byte[].class), anyInt(), anyInt());
    doAnswer(invocation -> {
        byte[] buf = invocation.getArgument(0);
        captured.write(buf);
        return null;
      })
      .when(responseOutputStream)
      .write(any(byte[].class));
    return captured;
  }

  private void stubObjectType(FileHandleAssociateType type) {
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(type.toString());
  }

  private static final FileHandleAssociateType[] STREAMED_TYPES = {
    FileHandleAssociateType.UserProfileAttachment,
    FileHandleAssociateType.TeamAttachment,
    FileHandleAssociateType.DataAccessRequestAttachment,
  };

  private HttpServletResponse getStreamedResponse(
    FileHandleAssociateType type,
    String upstreamContentType
  ) throws Exception {
    stubObjectType(type);
    stubFileUrl(
      FILE_URL,
      HttpServletResponse.SC_OK,
      upstreamContentType,
      "contents".getBytes()
    );
    HttpServletResponse response = mock(HttpServletResponse.class);
    when(response.getOutputStream()).thenReturn(responseOutputStream);
    servlet.doGet(mockRequest, response);
    return response;
  }

  @Test
  public void testDoGetStreamedInlineTypeSendsMediaType() throws Exception {
    for (FileHandleAssociateType type : STREAMED_TYPES) {
      HttpServletResponse response = getStreamedResponse(
        type,
        "Image/PNG; charset=binary"
      );

      verify(response).setContentType("image/png");
      verify(response).setHeader("Content-Disposition", "inline");
      verify(response).setHeader("X-Content-Type-Options", "nosniff");
    }
  }

  @Test
  public void testDoGetStreamedNonInlineTypeForcesDownload() throws Exception {
    for (FileHandleAssociateType type : STREAMED_TYPES) {
      for (String contentType : new String[] {
        "text/html",
        "image/svg+xml",
        null,
      }) {
        HttpServletResponse response = getStreamedResponse(type, contentType);

        verify(response).setContentType("application/octet-stream");
        verify(response).setHeader("Content-Disposition", "attachment");
        verify(response).setHeader("X-Content-Type-Options", "nosniff");
      }
    }
  }

  @Test
  public void testDoGetStreamedFileUnavailable() throws Exception {
    // A redirect is not followed
    for (int status : new int[] { 302, 403, 404, 500 }) {
      stubObjectType(FileHandleAssociateType.UserProfileAttachment);
      List<StubConnection> connections = stubFileUrl(
        FILE_URL,
        status,
        "image/png",
        "contents".getBytes()
      );
      HttpServletResponse response = mock(HttpServletResponse.class);

      servlet.doGet(mockRequest, response);

      verify(response).setStatus(HttpServletResponse.SC_BAD_GATEWAY);
      verify(response).setHeader("Cache-Control", "no-store");
      verify(response, never()).getOutputStream();
      assertEquals(1, connections.size());
      assertFalse(connections.get(0).getInstanceFollowRedirects());
    }
  }

  @Test
  public void testDoGetStreamedFileFailsBeforeResponseCommitted()
    throws Exception {
    List<LogRecord> records = new ArrayList<>();
    Handler logHandler = new Handler() {
      @Override
      public void publish(LogRecord logRecord) {
        records.add(logRecord);
      }

      @Override
      public void flush() {
        // Nothing is buffered
      }

      @Override
      public void close() {
        // Nothing to close
      }
    };
    Logger logger = Logger.getLogger(
      FileHandleAssociationServlet.class.getName()
    );
    logger.addHandler(logHandler);
    try {
      stubObjectType(FileHandleAssociateType.UserProfileAttachment);
      stubStreamingUrlAndCaptureResponse("contents".getBytes(), "image/png");
      when(mockResponse.getOutputStream())
        .thenThrow(new IOException("failed: " + FILE_URL));

      servlet.doGet(mockRequest, mockResponse);
    } finally {
      logger.removeHandler(logHandler);
    }

    // The error must not keep the file's long-lived cache header
    InOrder inOrder = inOrder(mockResponse);
    inOrder
      .verify(mockResponse)
      .setHeader(
        "Cache-Control",
        "max-age=" + GWTAllCacheFilter.CACHE_TIME_SECONDS
      );
    inOrder.verify(mockResponse).resetBuffer();
    inOrder.verify(mockResponse).setHeader("Cache-Control", "no-store");
    inOrder.verify(mockResponse).setStatus(HttpServletResponse.SC_BAD_GATEWAY);
    // A presigned URL gives access to the file, so it must not be logged
    assertEquals(1, records.size());
    LogRecord logged = records.get(0);
    assertNull(logged.getThrown());
    assertFalse(
      (logged.getMessage() + Arrays.toString(logged.getParameters())).contains(
          "secret"
        )
    );
  }

  @Test
  public void testDoGetStreamedFileFailsAfterResponseCommitted()
    throws Exception {
    stubObjectType(FileHandleAssociateType.UserProfileAttachment);
    stubStreamingUrlAndCaptureResponse("contents".getBytes(), "image/png");
    when(mockResponse.getOutputStream()).thenThrow(new IOException("closed"));
    when(mockResponse.isCommitted()).thenReturn(true);

    servlet.doGet(mockRequest, mockResponse);

    verify(mockResponse, never()).setStatus(anyInt());
    verify(mockResponse, never()).resetBuffer();
  }

  @Test
  public void testDoGetRedirectsToOtherHosts() throws Exception {
    String url = "https://files.example.org/file.png";
    for (FileHandleAssociateType type : STREAMED_TYPES) {
      stubObjectType(type);
      List<StubConnection> connections = stubFileUrl(
        url,
        HttpServletResponse.SC_OK,
        "image/png",
        "contents".getBytes()
      );
      HttpServletResponse response = mock(HttpServletResponse.class);

      servlet.doGet(mockRequest, response);

      verify(response).sendRedirect(url);
      assertTrue(connections.isEmpty());
    }
  }

  @Test
  public void testIsFileStoreUrl() throws Exception {
    for (String url : new String[] {
      "https://data.prod.sagebase.org/1/file.png?Signature=abc",
      "https://data.dev.sagebase.org/1/file.png",
      "https://s3.amazonaws.com/proddata.sagebase.org/file",
      "https://proddata.sagebase.org.s3.amazonaws.com/file",
      "https://bucket.s3.us-west-2.amazonaws.com/file",
      "https://bucket.s3-us-west-2.amazonaws.com/file",
      "https://bucket.s3.dualstack.us-east-1.amazonaws.com/file",
      "https://bucket.s3-accelerate.amazonaws.com/file",
      "https://S3.AMAZONAWS.COM/bucket/file",
      "https://storage.googleapis.com/bucket/file",
    }) {
      assertTrue(
        url,
        FileHandleAssociationServlet.isFileStoreUrl(new URL(url))
      );
    }
    for (String url : new String[] {
      "http://s3.amazonaws.com/bucket/file",
      "file:///s3.amazonaws.com/file",
      "https://s3.amazonaws.com.example.org/file",
      "https://s3.amazonaws.com@example.org/file",
      "https://storage.googleapis.com.example.org/file",
      "https://xdata.prod.sagebase.org/file",
      "https://notS3.amazonaws.com/file",
      "https://s3.example.amazonaws.com/file",
      "https://name.us-east-1.elb.amazonaws.com/file",
      "https://localhost/file",
      "https://s3" + ".dualstack".repeat(10_000) + ".example.org/file",
    }) {
      assertFalse(
        url,
        FileHandleAssociationServlet.isFileStoreUrl(new URL(url))
      );
    }
  }

  @Test
  public void testDoGet() throws Exception {
    servlet.doGet(mockRequest, mockResponse);

    ArgumentCaptor<FileHandleAssociation> fhaCaptor = ArgumentCaptor.forClass(
      FileHandleAssociation.class
    );
    verify(mockSynapse).getFileURL(fhaCaptor.capture());
    verify(mockResponse).sendRedirect(resolvedUrl.toString());
    FileHandleAssociation fha = fhaCaptor.getValue();
    assertEquals(objectId, fha.getAssociateObjectId());
    assertEquals(
      FileHandleAssociateType.VerificationSubmission,
      fha.getAssociateObjectType()
    );
    assertEquals(fileHandleId, fha.getFileHandleId());

    // as an additional test, verify that synapse client is set up
    verify(mockSynapse).setBearerAuthorizationToken(sessionToken);

    // look for 30 second cache header
    verify(mockResponse)
      .setHeader(
        WebConstants.CACHE_CONTROL_KEY,
        "max-age=" + FileHandleAssociationServlet.CACHE_TIME_SECONDS
      );
  }

  @Test
  public void testDoGetRawFileHandle() throws Exception {
    when(mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_ID_PARAM_KEY))
      .thenReturn(null);
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(null);

    servlet.doGet(mockRequest, mockResponse);

    ArgumentCaptor<String> stringCaptor = ArgumentCaptor.forClass(String.class);
    verify(mockSynapse).getFileHandleTemporaryUrl(stringCaptor.capture());
    verify(mockResponse).sendRedirect(rawFileUrl.toString());
    assertEquals(fileHandleId, stringCaptor.getValue());

    // look for 30 second cache header
    verify(mockResponse)
      .setHeader(
        WebConstants.CACHE_CONTROL_KEY,
        "max-age=" + FileHandleAssociationServlet.CACHE_TIME_SECONDS
      );
  }

  @Test
  public void testDoGetError() throws Exception {
    String errorMessage = "An error from the service call";
    when(mockSynapse.getFileURL(any(FileHandleAssociation.class)))
      .thenThrow(new SynapseForbiddenException(errorMessage));
    servlet.doGet(mockRequest, mockResponse);

    // redirects to an error place
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(mockResponse).sendRedirect(captor.capture());
    String v = captor.getValue();
    assertTrue(v.contains("Error:"));
  }

  @Test
  public void testDoGetUserProfileAttachmentStreamsAndCaches()
    throws Exception {
    verifyStreamsAndCaches(FileHandleAssociateType.UserProfileAttachment);
  }

  @Test
  public void testDoGetTeamAttachmentStreamsAndCaches() throws Exception {
    verifyStreamsAndCaches(FileHandleAssociateType.TeamAttachment);
  }

  private void verifyStreamsAndCaches(FileHandleAssociateType type)
    throws Exception {
    stubObjectType(type);
    byte[] payload = "image-bytes".getBytes();
    ByteArrayOutputStream captured = stubStreamingUrlAndCaptureResponse(
      payload,
      "image/png"
    );

    servlet.doGet(mockRequest, mockResponse);

    // No redirect on the streaming path.
    verify(mockResponse, never()).sendRedirect(anyString());
    // Long-lived cache header for public profile/team attachments.
    verify(mockResponse)
      .setHeader(
        eq("Cache-Control"),
        eq("max-age=" + GWTAllCacheFilter.CACHE_TIME_SECONDS)
      );
    assertArrayEquals(payload, captured.toByteArray());
  }

  @Test
  public void testDoGetDataAccessRequestAttachmentStreamsPdfContentType()
    throws Exception {
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(
        FileHandleAssociateType.DataAccessRequestAttachment.toString()
      );
    byte[] payload = "%PDF-1.4 fake eDUC contents".getBytes();
    ByteArrayOutputStream captured = stubStreamingUrlAndCaptureResponse(
      payload,
      "application/pdf"
    );

    servlet.doGet(mockRequest, mockResponse);

    // SWC-7960: PDF is on the safe-inline whitelist so it renders in an iframe preview.
    verify(mockResponse, never()).sendRedirect(anyString());
    verify(mockResponse).setContentType("application/pdf");
    verify(mockResponse).setHeader("Content-Disposition", "inline");
    verify(mockResponse).setHeader("X-Content-Type-Options", "nosniff");
    // Contents may include identifying information; must not be stored anywhere.
    verify(mockResponse).setHeader("Cache-Control", "no-store");
    assertArrayEquals(payload, captured.toByteArray());
  }

  @Test
  public void testDoGetDataAccessRequestAttachmentForcesDownloadForNonInlineType()
    throws Exception {
    // A traditional (non-eDUC) DUC could be uploaded as DOCX, plain text, HTML, SVG, etc. Serving
    // arbitrary user-uploaded content inline from the app origin would enable stored XSS, so any
    // type outside the safe-inline whitelist must be forced to download.
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(
        FileHandleAssociateType.DataAccessRequestAttachment.toString()
      );
    byte[] payload = "traditional duc contents".getBytes();
    ByteArrayOutputStream captured = stubStreamingUrlAndCaptureResponse(
      payload,
      "text/plain"
    );

    servlet.doGet(mockRequest, mockResponse);

    verify(mockResponse, never()).sendRedirect(anyString());
    verify(mockResponse).setContentType("application/octet-stream");
    // Not on the inline whitelist → force download.
    verify(mockResponse).setHeader("Content-Disposition", "attachment");
    verify(mockResponse).setHeader("X-Content-Type-Options", "nosniff");
    verify(mockResponse).setHeader("Cache-Control", "no-store");
    assertArrayEquals(payload, captured.toByteArray());
  }

  @Test
  public void testGetInlineContentType() {
    for (String safe : new String[] {
      "application/pdf",
      "image/png",
      "image/jpeg",
      "image/gif",
      "image/webp",
    }) {
      assertEquals(
        safe,
        FileHandleAssociationServlet.getInlineContentType(safe)
      );
    }
    // Case- and parameter-tolerant; the result carries only the media type.
    assertEquals(
      "application/pdf",
      FileHandleAssociationServlet.getInlineContentType(
        "Application/PDF; charset=binary"
      )
    );
    for (String unsafe : new String[] {
      "image/svg+xml", // XML that can execute JS
      "text/html",
      "application/xhtml+xml",
      "text/plain",
      "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
      "",
      ";",
      null,
    }) {
      assertNull(
        unsafe,
        FileHandleAssociationServlet.getInlineContentType(unsafe)
      );
    }
  }

  @Test
  public void testDoGetDataAccessRequestAttachmentErrorRedirects()
    throws Exception {
    when(
      mockRequest.getParameter(WebConstants.ASSOCIATED_OBJECT_TYPE_PARAM_KEY)
    )
      .thenReturn(
        FileHandleAssociateType.DataAccessRequestAttachment.toString()
      );
    when(mockSynapse.getFileURL(any(FileHandleAssociation.class)))
      .thenThrow(new SynapseForbiddenException("nope"));

    servlet.doGet(mockRequest, mockResponse);

    // Same failure handling as all other branches: redirect to error place.
    ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
    verify(mockResponse).sendRedirect(captor.capture());
    assertTrue(captor.getValue().contains("Error:"));
    // Content-Type must not be set when the URL lookup failed.
    verify(mockResponse, never()).setContentType(anyString());
  }
}
