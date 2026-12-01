package org.sagebionetworks.web.unitclient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.sagebionetworks.web.client.Html5Historian;
import org.sagebionetworks.web.client.jsinterop.swcapp.SWCHistory;

@RunWith(MockitoJUnitRunner.class)
public class Html5HistorianTest {

  @Mock
  SWCHistory mockHistory;

  Html5Historian historian;
  List<String> placeChanges = new ArrayList<>();
  List<String> samePageChanges = new ArrayList<>();
  SWCHistory.Listener routerListener;

  @Before
  public void setUp() {
    Html5Historian.setHistory(mockHistory);
    historian = new Html5Historian();
    historian.addValueChangeHandler(event -> placeChanges.add(event.getValue())
    );
    historian.listen(samePageChanges::add);
    ArgumentCaptor<SWCHistory.Listener> captor = ArgumentCaptor.forClass(
      SWCHistory.Listener.class
    );
    verify(mockHistory).listen(captor.capture());
    routerListener = captor.getValue();
  }

  @Test
  public void testUrlOfNewOwnerIsPlaceChange() {
    routerListener.onChange("/Synapse:syn1", true);

    assertEquals(List.of("Synapse:syn1"), placeChanges);
    assertTrue(samePageChanges.isEmpty());
  }

  @Test
  public void testUrlWithinSameFeatureIsNotPlaceChange() {
    routerListener.onChange("/DataAccessManagement:default/Submissions", false);

    assertTrue(placeChanges.isEmpty());
    assertEquals(
      List.of("DataAccessManagement:default/Submissions"),
      samePageChanges
    );
  }

  @Test
  public void testNewItemPushesThroughRouter() {
    when(mockHistory.getPath()).thenReturn("/Home:0");

    historian.newItem("Synapse:syn1", false);

    verify(mockHistory).push("/Synapse:syn1");
    assertTrue(placeChanges.isEmpty());
  }
}
