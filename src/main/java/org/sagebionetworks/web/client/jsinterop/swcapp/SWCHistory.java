package org.sagebionetworks.web.client.jsinterop.swcapp;

import jsinterop.annotations.JsFunction;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

/** The app router's history, from SRC's {@code SWCApp.startSWCApp}. */
@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class SWCHistory {

  @FunctionalInterface
  @JsFunction
  public interface Listener {
    /**
     * @param isNewOwner false when the URL stays within the same React feature, whose router shows it
     */
    void onChange(String path, boolean isNewOwner);
  }

  public native String getPath();

  public native void push(String path);

  public native void replace(String path);

  public native void listen(Listener listener);
}
