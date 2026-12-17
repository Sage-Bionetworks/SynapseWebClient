package org.sagebionetworks.web.client.jsinterop;

import jsinterop.annotations.JsFunction;
import jsinterop.annotations.JsOverlay;
import jsinterop.annotations.JsPackage;
import jsinterop.annotations.JsType;

@JsType(isNative = true, namespace = JsPackage.GLOBAL, name = "Object")
public class SynapseFooterProps extends ReactComponentProps {

  String portalVersion;
  String srcVersion;
  String repoVersion;

  @JsFunction
  public interface Callback {
    void run();
  }

  Callback onExperimentalFeaturesSaved;

  @JsOverlay
  public static SynapseFooterProps create(
    String portalVersion,
    String srcVersion,
    String repoVersion,
    Callback onExperimentalFeaturesSaved
  ) {
    SynapseFooterProps props = new SynapseFooterProps();
    props.portalVersion = portalVersion;
    props.srcVersion = srcVersion;
    props.repoVersion = repoVersion;
    props.onExperimentalFeaturesSaved = onExperimentalFeaturesSaved;
    return props;
  }
}
