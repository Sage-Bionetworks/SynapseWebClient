package org.sagebionetworks.web.client.mvp;

import com.google.gwt.activity.shared.Activity;
import com.google.gwt.activity.shared.ActivityMapper;
import com.google.gwt.place.shared.Place;
import org.sagebionetworks.web.client.SynapsePlaceController;
import org.sagebionetworks.web.client.place.ReactRoutedPlace;

/**
 * Keeps the current activity when a place change stays inside the React feature that is shown, so GWT doesn't restart
 * the page and SRC's router handles the change. ActivityManager still asks the current activity whether it may stop
 * first, so unsaved changes are still asked about.
 */
public class ReactFeatureActivityMapper implements ActivityMapper {

  private final ActivityMapper mapper;
  private final SynapsePlaceController placeController;
  private Activity current;

  public ReactFeatureActivityMapper(
    ActivityMapper mapper,
    SynapsePlaceController placeController
  ) {
    this.mapper = mapper;
    this.placeController = placeController;
  }

  @Override
  public Activity getActivity(Place place) {
    if (
      current == null ||
      !ReactRoutedPlace.isSameReactFeature(
        placeController.getPlaceBeforeChange(),
        place
      )
    ) {
      current = mapper.getActivity(place);
    }
    return current;
  }
}
