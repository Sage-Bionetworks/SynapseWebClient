package org.sagebionetworks.web.client.jsinterop;

import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class ErrorPageProps extends ReactComponentProps {

  String type;
  String message;
  String id;
  double version;
  String objectType;

  @JsOverlay
  public static ErrorPageProps create(
    String type,
    String message,
    String id,
    Long version,
    String objectType
  ) {
    ErrorPageProps props = new ErrorPageProps();
    props.type = type;
    props.message = message;
    props.id = id;
    if (version != null) {
      props.version = version.doubleValue();
    }
    props.objectType = objectType;
    return props;
  }
}
