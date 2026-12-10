package org.sagebionetworks.web.unitclient.mvp;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gwt.activity.shared.Activity;
import com.google.gwt.activity.shared.ActivityManager;
import com.google.gwt.activity.shared.ActivityMapper;
import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceController;
import com.google.gwt.place.shared.PlaceHistoryHandler.Historian;
import com.google.gwt.place.shared.PlaceHistoryMapper;
import com.google.gwt.user.client.ui.AcceptsOneWidget;
import com.google.web.bindery.event.shared.SimpleEventBus;
import org.junit.Before;
import org.junit.Test;
import org.sagebionetworks.web.client.SynapsePlaceController;
import org.sagebionetworks.web.client.mvp.ReactFeatureActivityMapper;
import org.sagebionetworks.web.client.place.DataAccessManagementPlace;
import org.sagebionetworks.web.client.place.Home;

/** Drives the mapper through GWT's ActivityManager, as Portal wires it. */
public class ReactFeatureActivityMapperTest {

  ActivityMapper mockMapper;
  SynapsePlaceController placeController;

  @Before
  public void before() {
    // A new activity for each place, as AppActivityMapper does.
    mockMapper = mock(ActivityMapper.class);
    when(mockMapper.getActivity(any(Place.class)))
      .thenAnswer(invocation -> mock(Activity.class));
    SimpleEventBus eventBus = new SimpleEventBus();
    placeController =
      new SynapsePlaceController(
        eventBus,
        mock(PlaceController.Delegate.class),
        mock(PlaceHistoryMapper.class),
        mock(Historian.class)
      );
    ActivityManager activityManager = new ActivityManager(
      new ReactFeatureActivityMapper(mockMapper, placeController),
      eventBus
    );
    activityManager.setDisplay(mock(AcceptsOneWidget.class));
  }

  @Test
  public void testKeepsThePageInsideTheShownFeature() {
    Place formTemplates = new DataAccessManagementPlace(
      "default/FormTemplates"
    );
    placeController.goTo(formTemplates);
    placeController.goTo(new DataAccessManagementPlace("default/Submissions"));
    placeController.goTo(
      new DataAccessManagementPlace("default/Submissions/1")
    );

    verify(mockMapper, times(1)).getActivity(any(Place.class));
  }

  @Test
  public void testRestartsThePageWhenShownAgain() {
    Place submissions = new DataAccessManagementPlace("default/Submissions");
    placeController.goTo(submissions);

    // e.g. GlobalApplicationState.refreshPage, after signing out
    placeController.showAgain(
      new DataAccessManagementPlace("default/Submissions")
    );

    verify(mockMapper, times(2)).getActivity(any(Place.class));
  }

  @Test
  public void testStartsANewPageWhenLeavingOrEnteringAFeature() {
    placeController.goTo(new Home(""));
    placeController.goTo(new DataAccessManagementPlace("default"));
    placeController.goTo(new Home(""));

    verify(mockMapper, times(3)).getActivity(any(Place.class));
  }
}
