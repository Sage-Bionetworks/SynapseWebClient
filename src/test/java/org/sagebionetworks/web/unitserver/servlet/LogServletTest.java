package org.sagebionetworks.web.unitserver.servlet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import org.apache.logging.log4j.Logger;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.sagebionetworks.web.server.servlet.LogServlet;

public class LogServletTest {

  @Mock
  HttpServletRequest mockRequest;

  @Mock
  HttpServletResponse mockResponse;

  @Mock
  Logger mockLogger;

  LogServlet servlet;

  @Captor
  ArgumentCaptor<String> lineCaptor;

  @Before
  public void setUp() {
    MockitoAnnotations.initMocks(this);
    servlet = new LogServlet(mockLogger);
  }

  @Test
  public void logsRecordAsOpenTelemetryLine() throws Exception {
    String json =
      "{\"severityText\":\"error\",\"eventName\":\"swc.uncaught_error\",\"body\":{\"buildId\":\"abc\"}}";
    BufferedReader br = new BufferedReader(new StringReader(json));
    when(mockRequest.getReader()).thenReturn(br);
    when(mockRequest.getHeader("User-Agent")).thenReturn("mockUserAgent");
    when(mockRequest.getRemoteAddr()).thenReturn("1.2.3.4");

    servlet.doPost(mockRequest, mockResponse);

    verify(mockLogger).info(lineCaptor.capture());
    JSONObject jsonObject = new JSONObject(lineCaptor.getValue());
    assertEquals("ERROR", jsonObject.get("severityText").toString());
    assertEquals(17, jsonObject.getInt("severityNumber"));
    assertEquals("swc.uncaught_error", jsonObject.get("eventName").toString());
    assertEquals("abc", jsonObject.getJSONObject("body").getString("buildId"));
    assertFalse(jsonObject.isNull("observedTimestamp"));
    assertEquals(
      "synapse-web-client",
      jsonObject.getJSONObject("resource").getString("service.name")
    );
    assertEquals(
      "mockUserAgent",
      jsonObject.getJSONObject("attributes").getString("user_agent.original")
    );
    assertEquals(
      "1.2.3.4",
      jsonObject.getJSONObject("attributes").getString("client.address")
    );

    verify(mockResponse).setStatus(HttpServletResponse.SC_NO_CONTENT);
  }

  @Test
  public void serverAttributesOverrideClientValues() throws Exception {
    String json =
      "{\"eventName\":\"swc.uncaught_error\",\"timestamp\":\"2000-01-01T00:00:00Z\",\"attributes\":{\"user_agent.original\":\"fromClient\",\"client.address\":\"fromClient\",\"client.timestamp\":\"fromClient\"}}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));
    when(mockRequest.getHeader("User-Agent")).thenReturn("mockUserAgent");
    // A client-set X-Forwarded-For is ignored; Tomcat's RemoteIpValve has already resolved the address
    when(mockRequest.getHeader("X-Forwarded-For")).thenReturn("6.6.6.6");
    when(mockRequest.getRemoteAddr()).thenReturn("1.2.3.4");

    servlet.doPost(mockRequest, mockResponse);

    verify(mockLogger).info(lineCaptor.capture());
    JSONObject line = new JSONObject(lineCaptor.getValue());
    JSONObject attributes = line.getJSONObject("attributes");
    assertEquals("mockUserAgent", attributes.getString("user_agent.original"));
    assertEquals("1.2.3.4", attributes.getString("client.address"));
    // The client's timestamp is kept only as an attribute
    assertEquals(
      "2000-01-01T00:00:00Z",
      attributes.getString("client.timestamp")
    );
    assertFalse(line.has("timestamp"));
  }

  @Test
  public void invalidJson() throws Exception {
    BufferedReader br = new BufferedReader(new StringReader("not json"));
    when(mockRequest.getReader()).thenReturn(br);

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    verifyNoInteractions(mockLogger);
  }

  @Test
  public void unknownEventNameRejected() throws Exception {
    String json = "{\"severityText\":\"ERROR\",\"eventName\":\"swc.made_up\"}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    verifyNoInteractions(mockLogger);
  }

  @Test
  public void synapseReactClientErrorBoundaryEventAccepted() throws Exception {
    String json =
      "{\"severityText\":\"ERROR\",\"eventName\":\"src.error_boundary\"}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_NO_CONTENT);
    verify(mockLogger).info(anyString());
  }

  @Test
  public void missingEventNameRejected() throws Exception {
    String json = "{\"severityText\":\"ERROR\",\"body\":\"no event name\"}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    verifyNoInteractions(mockLogger);
  }

  @Test
  public void unreadableBody() throws Exception {
    when(mockRequest.getReader()).thenThrow(new IOException("disconnected"));

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    verifyNoInteractions(mockLogger);
  }

  @Test
  public void unknownSeverityIsLeftOut() throws Exception {
    String json =
      "{\"severityText\":\"LOUD\",\"eventName\":\"swc.uncaught_error\"}";
    BufferedReader br = new BufferedReader(new StringReader(json));
    when(mockRequest.getReader()).thenReturn(br);

    servlet.doPost(mockRequest, mockResponse);

    verify(mockLogger).info(lineCaptor.capture());
    JSONObject jsonObject = new JSONObject(lineCaptor.getValue());
    assertFalse(jsonObject.has("severityText"));
    assertFalse(jsonObject.has("severityNumber"));

    verify(mockResponse).setStatus(HttpServletResponse.SC_NO_CONTENT);
  }

  @Test
  public void scrubsClientStrings() throws Exception {
    String json =
      "{\"eventName\":\"src.error_boundary\"," +
      "\"body\":{\"message\":\"failed for jane@example.org\",\"list\":[\"Bearer eyJa.eyJb.c\",5]}," +
      "\"attributes\":{\"count\":3,\"nested\":{\"url\":\"https://x.org/f.txt?sig=secret\"}}}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));
    when(mockRequest.getHeader("User-Agent")).thenReturn("mockUserAgent");
    when(mockRequest.getRemoteAddr()).thenReturn("1.2.3.4");

    servlet.doPost(mockRequest, mockResponse);

    verify(mockLogger).info(lineCaptor.capture());
    String line = lineCaptor.getValue();
    assertFalse(line.contains("jane@example.org"));
    assertFalse(line.contains("eyJa"));
    assertFalse(line.contains("secret"));
    JSONObject jsonObject = new JSONObject(line);
    JSONObject body = jsonObject.getJSONObject("body");
    assertEquals("failed for {email}", body.getString("message"));
    assertEquals("{token}", body.getJSONArray("list").getString(0));
    assertEquals(5, body.getJSONArray("list").getInt(1));
    JSONObject attributes = jsonObject.getJSONObject("attributes");
    assertEquals(3, attributes.getInt("count"));
    assertEquals(
      "https://x.org/f.txt",
      attributes.getJSONObject("nested").getString("url")
    );
    assertEquals("mockUserAgent", attributes.getString("user_agent.original"));
    assertEquals("1.2.3.4", attributes.getString("client.address"));
  }

  @Test
  public void scrubsStringBody() throws Exception {
    String json =
      "{\"eventName\":\"swc.uncaught_error\",\"body\":\"failed for jane@example.org\"}";
    when(mockRequest.getReader())
      .thenReturn(new BufferedReader(new StringReader(json)));

    servlet.doPost(mockRequest, mockResponse);

    verify(mockLogger).info(lineCaptor.capture());
    assertEquals(
      "failed for {email}",
      new JSONObject(lineCaptor.getValue()).getString("body")
    );
  }

  @Test
  public void requestAtSizeLimitIsLogged() throws Exception {
    when(mockRequest.getReader())
      .thenReturn(
        new BufferedReader(
          new StringReader(recordOfLength(LogServlet.MAX_REQUEST_LENGTH))
        )
      );

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse).setStatus(HttpServletResponse.SC_NO_CONTENT);
    verify(mockLogger).info(anyString());
  }

  @Test
  public void requestOverSizeLimitRejected() throws Exception {
    when(mockRequest.getReader())
      .thenReturn(
        new BufferedReader(
          new StringReader(recordOfLength(LogServlet.MAX_REQUEST_LENGTH + 1))
        )
      );

    servlet.doPost(mockRequest, mockResponse);

    verify(mockResponse)
      .setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
    verifyNoInteractions(mockLogger);
  }

  /**
   * Returns a valid log record that is exactly the given number of characters long.
   */
  private static String recordOfLength(int length) {
    String prefix = "{\"eventName\":\"src.error_boundary\",\"body\":\"";
    String suffix = "\"}";
    return (
      prefix + "x".repeat(length - prefix.length() - suffix.length()) + suffix
    );
  }
}
