package org.sagebionetworks.web.server.servlet;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Accepts CSP violation reports from the browser and writes each one to portal.log (shipped to CloudWatch) as a
 * single line (the portal.log prefix, then the JSON), in the same OpenTelemetry format as LogServlet. The content
 * type must be application/reports+json or application/csp-report, but the body is read by its shape, whichever
 * type it was sent as: a report-to array, a report-uri {"csp-report": {...}} object, or a single report-to entry.
 */
public class CSPReportServlet extends HttpServlet {

  private static final long serialVersionUID = 1L;
  // Limits how many log lines a single request can produce. Entries past this are ignored
  public static final int MAX_REPORTS_PER_REQUEST = 50;

  // Same logger as LogServlet; see CLIENT_LOG_NAME
  private final transient Logger clientLog;

  public CSPReportServlet() {
    this(LogManager.getLogger(LogServlet.CLIENT_LOG_NAME));
  }

  /**
   * Unit test can pass in a mock logger.
   */
  public CSPReportServlet(Logger clientLog) {
    this.clientLog = clientLog;
  }

  @Override
  public void doPost(HttpServletRequest request, HttpServletResponse response) {
    // valueOf turns a missing content type into "null", which matches neither format below
    String contentType = String.valueOf(request.getContentType());
    String userAgent = request.getHeader("User-Agent");
    // See LogServlet.doPost
    String clientAddress = request.getRemoteAddr();
    // startsWith, not equals, in case the browser adds extras like "; charset=utf-8" after the type
    if (
      !contentType.startsWith("application/reports+json") &&
      !contentType.startsWith("application/csp-report")
    ) {
      response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
      return;
    }
    try {
      // The body's shape, not the content type, decides how it's read: browsers don't always send the content type
      // the spec pairs with their format
      Object json = new JSONTokener(IOUtils.toString(request.getReader()))
        .nextValue();
      // Safari (seen in 18.5) sends a single report-to entry, not in an array, as application/csp-report (SWC-8178).
      // Wrap it so the report-to loop below handles it
      if (
        json instanceof JSONObject && !((JSONObject) json).has("csp-report")
      ) {
        json = new JSONArray().put(json);
      }
      if (json instanceof JSONArray) {
        // report-to: a JSON array of reports (https://w3c.github.io/reporting/).
        // The array can also hold other report types (e.g. deprecation), which are skipped.
        // Malformed entries are skipped too, so one bad entry doesn't fail the whole batch.
        JSONArray reports = (JSONArray) json;
        int n = Math.min(reports.length(), MAX_REPORTS_PER_REQUEST);
        for (int i = 0; i < n; i++) {
          JSONObject report = reports.optJSONObject(i);
          if (
            report == null || !"csp-violation".equals(report.optString("type"))
          ) continue;
          JSONObject reportBody = report.optJSONObject("body");
          if (reportBody == null) continue;
          // age is how many milliseconds ago the violation happened. Clamped at 0 in case of clock drift
          long ageMs = Math.max(0, report.optLong("age", 0));
          log(
            Instant.now().minusMillis(ageMs),
            reportBody,
            report.optString("url", null),
            userAgent,
            clientAddress
          );
        }
      } else if (json instanceof JSONObject) {
        // report-uri (older browsers): {"csp-report": {...}}
        // (https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Content-Security-Policy/report-uri)
        JSONObject cspReport = ((JSONObject) json).getJSONObject("csp-report");
        log(
          // This format has no age, so use the time the report was received
          Instant.now(),
          cspReport,
          cspReport.optString("document-uri", null),
          userAgent,
          clientAddress
        );
      } else {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return;
      }
    } catch (IOException | JSONException e) {
      response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
      return;
    }
    // Browsers treat any non-2xx response as a failure and eventually stop sending to this endpoint
    response.setStatus(HttpServletResponse.SC_NO_CONTENT);
  }

  /**
   * Writes one CSP violation as a LogServlet-format log line.
   */
  private void log(
    Instant timestamp,
    JSONObject reportBody,
    String url,
    String userAgent,
    String clientAddress
  ) {
    JSONObject attributes = new JSONObject();
    attributes.put("url.template", toUrlTemplate(url));
    attributes.put("url.domain", toDomain(url));
    // Read before scrubbing, which replaces the body's referrer with its template
    attributes.put(
      "synapse.referrer.origin",
      toOrigin(reportBody.optString("referrer", null))
    );
    scrubReportBody(reportBody);

    JSONObject logRecord = new JSONObject();
    logRecord.put("timestamp", timestamp.toString());
    logRecord.put("severityText", "WARN");
    logRecord.put("eventName", "csp.violation");
    logRecord.put("body", reportBody);
    logRecord.put("attributes", attributes);
    clientLog.info(
      LogServlet.toLogLine(logRecord, userAgent, clientAddress).toString()
    );
  }

  /**
   * Removes sensitive values from the report's URLs. Each list has both the report-to (e.g. documentURL) and
   * report-uri (e.g. document-uri) field names.
   */
  private static void scrubReportBody(JSONObject reportBody) {
    // Page URLs: the route can hold a token (e.g. /PasswordResetSignedToken:abc), so keep only the template
    for (String key : new String[] {
      "documentURL",
      "document-uri",
      "referrer",
    }) {
      if (reportBody.has(key)) {
        reportBody.put(key, toUrlTemplate(reportBody.optString(key)));
      }
    }

    // Resource URLs: keep the host and path, but drop the query and fragment, which can hold secrets
    // (e.g. S3 signatures), and any route token. Safari sends the page URL, token included, as sourceFile
    // for inline scripts (SWC-8178)
    for (String key : new String[] {
      "blockedURL",
      "blocked-uri",
      "sourceFile",
      "source-file",
    }) {
      if (reportBody.has(key)) {
        reportBody.put(key, scrubResourceUrl(reportBody.optString(key)));
      }
    }
  }

  // 'https://bucket.s3.amazonaws.com/f?X-Amz-Signature=…' → 'https://bucket.s3.amazonaws.com/f'
  // 'https://dev.synapse.org:443/Synapse:syn123'          → 'https://dev.synapse.org:443/Synapse:{token}'
  // 'https://www.synapse.org/generated/foo.js'            → unchanged
  // 'inline'                                              → unchanged
  static String scrubResourceUrl(String url) {
    String withoutQuery = url.split("[?#]", 2)[0];
    String template = toUrlTemplate(withoutQuery);
    // Keep the resource's host and path, unless the path has a route token: then keep only its template
    return template != null && template.endsWith(":{token}")
      ? toOrigin(withoutQuery) + template
      : withoutQuery;
  }

  // '/PasswordResetSignedToken:abc…' → '/PasswordResetSignedToken:{token}'
  // '/Synapse:syn123/wiki/456'       → '/Synapse:{token}'
  // '/'                              → '/'
  public static String toUrlTemplate(String href) {
    try {
      URI uri = new URI(href);

      if (!uri.isAbsolute()) {
        return null;
      }

      String first = Arrays
        .stream(uri.getRawPath().split("/"))
        .filter(segment -> !segment.isEmpty())
        .findFirst()
        .orElse("");

      int colon = first.indexOf(':');

      return colon == -1
        ? "/" + first
        : "/" + first.substring(0, colon) + ":{token}";
    } catch (Exception e) {
      return null;
    }
  }

  /** Returns the URL's host (e.g. www.synapse.org), or null if it isn't an absolute URL. */
  public static String toDomain(String href) {
    try {
      return new URI(href).getHost();
    } catch (Exception e) {
      return null;
    }
  }

  /** Returns the URL's origin (e.g. https://www.synapse.org), or null if it isn't an absolute URL. */
  public static String toOrigin(String href) {
    try {
      URI uri = new URI(href);
      return uri.isAbsolute()
        ? uri.getScheme() + "://" + uri.getAuthority()
        : null;
    } catch (Exception e) {
      return null;
    }
  }
}
