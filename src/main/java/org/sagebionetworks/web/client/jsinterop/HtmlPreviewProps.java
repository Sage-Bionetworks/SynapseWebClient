package org.sagebionetworks.web.client.jsinterop;

import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class HtmlPreviewProps extends ReactComponentProps {

  String createdByUserId;
  String rawHtml;
  String entityId;
  Double versionNumber;

  @JsOverlay
  public static HtmlPreviewProps create(
    String createdByUserId,
    String rawHtml,
    String entityId,
    Double versionNumber
  ) {
    HtmlPreviewProps props = new HtmlPreviewProps();
    props.createdByUserId = createdByUserId;
    props.rawHtml = rawHtml;
    props.entityId = entityId;
    props.versionNumber = versionNumber;
    return props;
  }
}
