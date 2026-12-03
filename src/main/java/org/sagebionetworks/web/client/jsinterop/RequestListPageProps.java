package org.sagebionetworks.web.client.jsinterop;

import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class RequestListPageProps extends ReactComponentProps {

  @JsOverlay
  public static RequestListPageProps create() {
    return new RequestListPageProps();
  }
}
