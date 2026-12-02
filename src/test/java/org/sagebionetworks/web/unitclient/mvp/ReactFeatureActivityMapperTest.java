package org.sagebionetworks.web.unitclient.mvp;

import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gwt.activity.shared.Activity;
import com.google.gwt.activity.shared.ActivityMapper;
import com.google.gwt.place.shared.Place;
import com.google.gwt.place.shared.PlaceChangeEvent;
import com.google.gwt.place.shared.PlaceController;
import com.google.gwt.place.shared.PlaceHistoryHandler.Historian;
import com.google.gwt.place.shared.PlaceHistoryMapper;
import com.google.web.bindery.event.shared.SimpleEventBus;
import org.junit.Before;
import org.junit.Test;
import org.sagebionetworks.web.client.SynapsePlaceController;
import org.sagebionetworks.web.client.mvp.ReactFeatureActivityMapper;
import org.sagebionetworks.web.client.place.DataAccessManagementPlace;
import org.sagebionetworks.web.client.place.Home;

public class ReactFeatureActivityMapperTest {

  ActivityMapper mockMapper;
  SimpleEventBus eventBus;
  ReactFeatureActivityMapper mapper;
  Activity dashboardActivity;

  @Before
  public void before() {
    mockMapper = mock(ActivityMapper.class);
    eventBus = new SimpleEventBus();
    SynapsePlaceController placeController = new SynapsePlaceController(
      eventBus,
      mock(PlaceController.Delegate.class),
      mock(PlaceHistoryMapper.class),
      mock(Historian.class)
    );
    mapper = new ReactFeatureActivityMapper(mockMapper, placeController);
    dashboardActivity = mock(Activity.class);
  }

  /** What ActivityManager does on a place change, after SynapsePlaceController has seen it. */
  Activity changePlace(Place place) {
    eventBus.fireEvent(new PlaceChangeEvent(place));
    return mapper.getActivity(place);
  }

  @Test
  public void testKeepsTheActivityInsideTheShownFeature() {
    Place formTemplates = new DataAccessManagementPlace(
      "default/FormTemplates"
    );
    when(mockMapper.getActivity(formTemplates)).thenReturn(dashboardActivity);
    assertSame(dashboardActivity, changePlace(formTemplates));

    Place submissions = new DataAccessManagementPlace("default/Submissions");
    assertSame(dashboardActivity, changePlace(submissions));

    verify(mockMapper).getActivity(formTemplates);
    verify(mockMapper, never()).getActivity(submissions);
  }

  @Test
  public void testStartsANewActivityForAnotherPage() {
    Place dashboard = new DataAccessManagementPlace("default");
    when(mockMapper.getActivity(dashboard)).thenReturn(dashboardActivity);
    changePlace(dashboard);

    Place home = new Home("");
    Activity homeActivity = mock(Activity.class);
    when(mockMapper.getActivity(home)).thenReturn(homeActivity);

    assertSame(homeActivity, changePlace(home));
  }

  @Test
  public void testStartsANewActivityWhenEnteringAFeature() {
    Place home = new Home("");
    when(mockMapper.getActivity(home)).thenReturn(mock(Activity.class));
    changePlace(home);

    Place dashboard = new DataAccessManagementPlace("default");
    when(mockMapper.getActivity(dashboard)).thenReturn(dashboardActivity);

    assertSame(dashboardActivity, changePlace(dashboard));
  }
}
