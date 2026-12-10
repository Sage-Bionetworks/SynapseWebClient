package org.sagebionetworks.web.client;

import com.google.gwt.i18n.client.DateTimeFormat;
import com.google.gwt.i18n.client.DateTimeFormat.PredefinedFormat;
import com.google.gwt.i18n.client.NumberFormat;
import com.google.gwt.json.client.JSONValue;
import com.google.gwt.user.client.rpc.HasRpcToken;
import com.google.gwt.user.client.rpc.ServiceDefTarget;
import com.google.gwt.xhr.client.XMLHttpRequest;
import java.util.Date;
import org.sagebionetworks.web.client.utils.Callback;

public interface GWTWrapper {
  String getHostPageBaseURL();

  String getModuleBaseURL();

  void assignThisWindowWith(String url);

  void replaceCurrentWindowWith(String url);

  String encode(String decodedURL);

  String encodeQueryString(String queryString);

  String decodeQueryString(String queryString);

  XMLHttpRequest createXMLHttpRequest();

  NumberFormat getNumberFormat(String pattern);

  String getHostPrefix();

  String getHostName();

  String getCurrentURL();

  DateTimeFormat getDateTimeFormat(PredefinedFormat format);

  void scheduleFixedDelay(final Callback callback, int delayMs);

  void scheduleExecution(Callback callback, int delayMs);

  void scheduleDeferred(Callback callback);

  String getUserAgent();

  String getAppVersion();

  int nextRandomInt();

  void addDaysToDate(Date date, int days);

  boolean isWhitespace(String text);

  void newItem(String historyToken, boolean issueEvent);

  void replaceItem(String historyToken, boolean issueEvent);

  /** See {@link Html5Historian#pushItem(String)}. */
  void pushItem(String historyToken);

  String getCurrentHistoryToken();

  ServiceDefTarget asServiceDefTarget(Object service);

  HasRpcToken asHasRpcToken(Object service);

  String getUniqueElementId();

  void saveWindowPosition();

  void restoreWindowPosition();

  int nextInt(int upperBound);

  String getUniqueAliasName(String inputName);

  String getFriendlySize(double size, boolean abbreviatedUnits);

  DateTimeFormat getFormat(String formatPattern);

  DateTimeFormat getFormat(PredefinedFormat predefinedFormat);

  boolean isValidJSONArray(String json);

  JSONValue parseJSONStrict(String json);

  String escapeJsonString(String value);
}
