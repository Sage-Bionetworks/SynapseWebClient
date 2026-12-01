package org.sagebionetworks.web.client.jsinterop.swcapp;

import com.google.gwt.dom.client.Element;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;
import org.sagebionetworks.web.client.jsinterop.ReactDOMRoot;

/** SWC's one React root and app router, from SRC. */
@JsType(isNative = true, namespace = "SRC", name = "SWCApp")
public class SWCApp {

  public static native SWCHistory startSWCApp(
    Element container,
    SWCAppOptions options
  );

  /** In place of {@code ReactDOMClient.createRoot}: renders into the container through a portal of the one root. */
  public static native ReactDOMRoot createPortalRoot(Element container);
}
