package org.sagebionetworks.web.unitclient;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.sagebionetworks.web.client.Html5Historian;

public class Html5HistorianTest {

  @Test
  public void testATokenWithoutAQueryKeepsTheUrlsQuery() {
    assertTrue(
      Html5Historian.isShown("Synapse:syn1", "Synapse:syn1", "?replyId=2", true)
    );
  }

  @Test
  public void testATokenWithoutAQueryRemovesTheUrlsQueryWhenWrittenExactly() {
    assertFalse(
      Html5Historian.isShown(
        "Synapse:syn1",
        "Synapse:syn1",
        "?replyId=2",
        false
      )
    );
    assertTrue(
      Html5Historian.isShown("Synapse:syn1", "Synapse:syn1", "", false)
    );
  }

  @Test
  public void testATokenWithAQueryComparesTheQuery() {
    assertTrue(
      Html5Historian.isShown("Grid:0?taskIds=1", "Grid:0", "?taskIds=1", true)
    );
    assertFalse(
      Html5Historian.isShown("Grid:0?taskIds=2", "Grid:0", "?taskIds=1", true)
    );
  }

  @Test
  public void testAnotherPathIsNotShown() {
    assertFalse(Html5Historian.isShown("Grid:1", "Grid:0", "", true));
  }
}
