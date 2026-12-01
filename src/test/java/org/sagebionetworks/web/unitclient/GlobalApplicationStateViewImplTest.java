package org.sagebionetworks.web.unitclient;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.sagebionetworks.web.client.GlobalApplicationStateViewImpl.hrefToHandle;

import org.junit.Test;

public class GlobalApplicationStateViewImplTest {

  private static final String HREF = "/Synapse:syn1";

  @Test
  public void testHrefToHandleSameWindowLink() {
    assertEquals(HREF, hrefToHandle(false, HREF, null));
    assertEquals(HREF, hrefToHandle(false, HREF, "_self"));
  }

  @Test
  public void testHrefToHandleSkipsClickAlreadyHandled() {
    // e.g. a React Router <Link>, whose router navigates instead
    assertNull(hrefToHandle(true, HREF, null));
  }

  @Test
  public void testHrefToHandleSkipsOtherWindow() {
    assertNull(hrefToHandle(false, HREF, "_blank"));
  }

  @Test
  public void testHrefToHandleSkipsNonLink() {
    assertNull(hrefToHandle(false, null, null));
  }
}
