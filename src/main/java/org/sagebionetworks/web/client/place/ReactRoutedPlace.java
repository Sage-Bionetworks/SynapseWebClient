package org.sagebionetworks.web.client.place;

import com.google.gwt.place.shared.Place;
import java.util.Objects;

/**
 * A place that shows a React feature with its own routes. Moving between two places of the same feature is navigation
 * inside the feature: SRC's router shows the new route, and GWT keeps the page (and its React root) as it is.
 */
public interface ReactRoutedPlace {
  /** Identifies the feature instance this place shows, or null if this place doesn't show a routed feature. */
  String getReactFeatureRoot();

  static boolean isSameReactFeature(Place a, Place b) {
    if (
      !(a instanceof ReactRoutedPlace) ||
      !(b instanceof ReactRoutedPlace) ||
      a.getClass() != b.getClass()
    ) {
      return false;
    }
    String root = ((ReactRoutedPlace) a).getReactFeatureRoot();
    return (
      root != null &&
      Objects.equals(root, ((ReactRoutedPlace) b).getReactFeatureRoot())
    );
  }

  /** The part of a token before its first slash, e.g. "default" for "default/FormTemplates/1". */
  static String firstSegment(String token) {
    if (token == null) {
      return null;
    }
    int slash = token.indexOf('/');
    return slash < 0 ? token : token.substring(0, slash);
  }
}
