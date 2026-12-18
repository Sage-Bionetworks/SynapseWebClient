package org.sagebionetworks.web.shared;

import com.google.gwt.regexp.shared.MatchResult;
import com.google.gwt.regexp.shared.RegExp;

/**
 * Host names of Synapse previews: short-lived stacks that serve the web client at {@code <id>.previews.dev.synapse.org}
 * and the sign-in app at {@code accounts-<id>.previews.dev.synapse.org}, each with the REST API on its own origin.
 */
public class PreviewHosts {

  private static final String DOMAIN = ".previews.dev.synapse.org";
  private static final RegExp PREVIEW_HOST = RegExp.compile(
    "^(?:accounts-)?([a-z][a-z0-9]{2,15})\\.previews\\.dev\\.synapse\\.org$"
  );

  /**
   * @return the id of the preview the host name belongs to, or null if it is not a preview host
   */
  public static String getPreviewId(String hostName) {
    if (hostName == null) {
      return null;
    }
    MatchResult match = PREVIEW_HOST.exec(hostName.toLowerCase());
    return match == null ? null : match.getGroup(1);
  }

  public static boolean isPreviewHost(String hostName) {
    return getPreviewId(hostName) != null;
  }

  /**
   * @return the origin of the given preview's sign-in app, e.g. https://accounts-abc.previews.dev.synapse.org
   */
  public static String getAccountsOrigin(String previewId) {
    return "https://accounts-" + previewId + DOMAIN;
  }
}
