package org.sagebionetworks.web.client;

import com.google.gwt.core.client.JavaScriptObject;
import com.google.gwt.dom.client.Element;
import com.google.gwt.user.client.rpc.AsyncCallback;
import com.google.gwt.xhr.client.XMLHttpRequest;
import elemental2.dom.Blob;
import org.sagebionetworks.repo.model.file.FileHandleAssociateType;
import org.sagebionetworks.web.client.callback.MD5Callback;

public interface SynapseJSNIUtils {
  public String getCurrentHistoryToken();

  public void highlightCodeBlocks();

  public void loadTableSorters();

  public String getBaseFileHandleUrl();

  public String getFileHandleAssociationUrl(
    String objectId,
    FileHandleAssociateType objectType,
    String fileHandleId
  );

  public String getRawFileHandleUrl(String fileHandleId);

  /**
   * Fetch the given URL and report back an object URL for the response body.
   *
   * @param contentType the type of the blob, used in place of the response's Content-Type
   */
  public void fetchAsBlobUrl(
    String url,
    String contentType,
    AsyncCallback<String> callback
  );

  public int randomNextInt();

  public String getLocationPath();

  public String getLocationQueryString();

  public void setPageTitle(String newTitle);

  public void setPageDescription(String newDescription);

  public void uploadFileChunk(
    String contentType,
    JavaScriptObject blob,
    Long startByte,
    Long endByte,
    String url,
    XMLHttpRequest xhr,
    ProgressCallback callback
  );

  public boolean isFileAPISupported();

  public boolean isElementExists(String elementId);

  public String getFileUrl(String fileFieldId);

  public void getFileMd5(Blob blob, MD5Callback callback);

  public void getFilePartMd5(
    JavaScriptObject blob,
    int currentChunk,
    Long chunkSize,
    MD5Callback md5Callback
  );

  public void consoleLog(String message);

  public void consoleError(String message);

  public void consoleError(Throwable t);

  public void processMath(Element element);

  public void loadCss(String url);

  public String[] getSrcPersistentLocalStorageKeys();

  public String getCurrentURL();

  public String getCurrentHostName();

  /**
   * Sends the error to /Portal/log (CloudWatch) as an eventName log line.
   */
  public void logClientError(String eventName, Throwable t);

  String getProtocol(String url);

  String getHost(String url);

  String getHostname(String url);

  String getPort(String url);

  String getPathname(String url);

  void copyToClipboard();

  String sanitizeHtml(String html);

  boolean elementSupportsAttribute(Element el, String attribute);

  String getCdnEndpoint();

  String getAccessTokenCookieUrl();

  void scrollIntoView(Element el);

  /**
   * @return true if the element, or any of its ancestors, has the given CSS class. Unlike
   *     Element.hasClassName, this is safe to call on SVG elements.
   */
  boolean isWithinElementWithClass(Element el, String className);

  void showJiraIssueCollector(
    String issueSummary,
    String issueDescription,
    String jiraIssueCollectorURL,
    String principalId,
    String userDisplayName,
    String userEmailAddress,
    String synapseDataObjectId,
    String componentID,
    String accessRequirementId,
    String issuePriority
  );

  String getVersionsServletUrl();

  String getAppConfigServletUrl();

  long getLastModified(JavaScriptObject blob);

  String setHash(String hash);

  String getHash();
}
