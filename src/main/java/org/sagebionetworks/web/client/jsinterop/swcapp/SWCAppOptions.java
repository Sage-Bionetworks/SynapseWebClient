package org.sagebionetworks.web.client.jsinterop.swcapp;

import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;
import org.sagebionetworks.web.client.jsinterop.IsEditingStore;
import org.sagebionetworks.web.client.jsinterop.util.JsSupplier;

/** What SWC gives the app router (SRC {@code SWCAppOptions}). */
@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class SWCAppOptions {

  IsEditingStore isEditingStore;
  JsSupplier<Boolean> confirmDiscard;

  @JsOverlay
  public static SWCAppOptions create(
    IsEditingStore isEditingStore,
    JsSupplier<Boolean> confirmDiscard
  ) {
    SWCAppOptions options = new SWCAppOptions();
    options.isEditingStore = isEditingStore;
    options.confirmDiscard = confirmDiscard;
    return options;
  }
}
