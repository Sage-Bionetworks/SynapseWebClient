package org.sagebionetworks.web.unitclient.place;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.sagebionetworks.web.client.place.CuratorDashboardPlace;
import org.sagebionetworks.web.client.place.DataAccessManagementPlace;
import org.sagebionetworks.web.client.place.ReactRoutedPlace;
import org.sagebionetworks.web.client.place.SearchV2Place;
import org.sagebionetworks.web.client.place.Synapse;
import org.sagebionetworks.web.client.place.Synapse.EntityArea;
import org.sagebionetworks.web.client.place.UserAccessRequestHistoryPlace;

public class ReactRoutedPlaceTest {

  @Test
  public void testPagesOfTheSameFeature() {
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new DataAccessManagementPlace("default/FormTemplates"),
        new DataAccessManagementPlace("default/Submissions/12")
      )
    );
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new UserAccessRequestHistoryPlace("default"),
        new UserAccessRequestHistoryPlace("default/submissions/84")
      )
    );
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new CuratorDashboardPlace("0"),
        new CuratorDashboardPlace("0/edit/1002")
      )
    );
  }

  @Test
  public void testDifferentFeatures() {
    assertFalse(
      ReactRoutedPlace.isSameReactFeature(
        new DataAccessManagementPlace("default"),
        new UserAccessRequestHistoryPlace("default")
      )
    );
    assertFalse(
      ReactRoutedPlace.isSameReactFeature(
        new DataAccessManagementPlace("default"),
        null
      )
    );
  }

  @Test
  public void testMetadataTabOfTheSameEntity() {
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", null, EntityArea.METADATA, ""),
        new Synapse("syn123", null, EntityArea.METADATA, "create")
      )
    );
    assertFalse(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", null, EntityArea.METADATA, ""),
        new Synapse("syn456", null, EntityArea.METADATA, "")
      )
    );
  }

  @Test
  public void testMetadataTabWithSearchParams() {
    Synapse place = new Synapse("syn123/metadata?assignedToMe=true");

    assertEquals(EntityArea.METADATA, place.getArea());
    assertEquals("syn123/metadata?assignedToMe=true", place.toToken());
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(new Synapse("syn123/metadata"), place)
    );
    // The tab's own place, as EntityPageTop makes it, and a place parsed from React's URL
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", null, EntityArea.METADATA, null),
        place
      )
    );
  }

  @Test
  public void testTrailingCommaIsKeptInTheQueryString() {
    assertEquals(
      "syn123/metadata?taskIds=1,2,",
      new Synapse("syn123/metadata?taskIds=1,2,").toToken()
    );
    assertEquals("syn123/metadata", new Synapse("syn123/metadata,").toToken());
  }

  @Test
  public void testMetadataTabOfAVersion() {
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", 2L, EntityArea.METADATA, null),
        new Synapse("syn123.2/metadata/create")
      )
    );
    assertFalse(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", 2L, EntityArea.METADATA, null),
        new Synapse("syn123/metadata")
      )
    );
  }

  @Test
  public void testOtherEntityTabsAreNotRoutedFeatures() {
    assertNull(
      new Synapse("syn123", null, EntityArea.FILES, "").getReactFeatureRoot()
    );
    assertFalse(
      ReactRoutedPlace.isSameReactFeature(
        new Synapse("syn123", null, EntityArea.FILES, ""),
        new Synapse("syn123", null, EntityArea.FILES, "")
      )
    );
  }

  @Test
  public void testFirstSegment() {
    assertEquals("default", ReactRoutedPlace.firstSegment("default"));
    assertEquals(
      "default",
      ReactRoutedPlace.firstSegment("default/FormTemplates/1")
    );
    assertEquals(
      "default",
      ReactRoutedPlace.firstSegment("default/Submissions?accessRequirementId=1")
    );
    assertEquals("default", ReactRoutedPlace.firstSegment("default?query=x"));
    assertNull(ReactRoutedPlace.firstSegment(null));
  }

  @Test
  public void testSearchQueriesAreTheSameSearchPage() {
    assertTrue(
      ReactRoutedPlace.isSameReactFeature(
        new SearchV2Place("default"),
        new SearchV2Place("default?query=%7B%7D")
      )
    );
  }
}
