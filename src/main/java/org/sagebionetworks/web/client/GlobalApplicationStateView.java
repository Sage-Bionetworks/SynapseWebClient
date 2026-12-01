package org.sagebionetworks.web.client;

import com.google.gwt.user.client.Event.NativePreviewHandler;
import java.util.function.Predicate;

public interface GlobalApplicationStateView {
  void showVersionOutOfDateGlobalMessage();

  void initGlobalViewProperties();

  void showGetVersionError(String error);

  void back();

  void initSRCEndpoints(String repoEndpoint, String portalEndpoint);

  void addNativePreviewHandler(NativePreviewHandler handler);

  /**
   * Calls the handler with the href of each same-window link click that nothing on the page handled already (e.g. a
   * React Router link). When the handler returns true, the click's default action is prevented.
   */
  void addUnhandledLinkClickHandler(Predicate<String> handler);
}
