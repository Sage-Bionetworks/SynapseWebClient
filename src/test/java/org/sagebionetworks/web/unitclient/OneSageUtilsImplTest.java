package org.sagebionetworks.web.unitclient;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;
import org.sagebionetworks.web.client.GWTWrapper;
import org.sagebionetworks.web.client.OneSageUtilsImpl;

@RunWith(MockitoJUnitRunner.class)
public class OneSageUtilsImplTest {

  @Mock
  GWTWrapper mockGWTWrapper;

  OneSageUtilsImpl oneSageUtils;

  @Before
  public void before() {
    oneSageUtils = new OneSageUtilsImpl(mockGWTWrapper);
  }

  @Test
  public void testGetOneSageURLWithPreviewHost() {
    when(mockGWTWrapper.getHostName())
      .thenReturn("requestlist.previews.dev.synapse.org");

    // call under test
    String url = oneSageUtils.getOneSageURL();

    assertEquals(
      "https://accounts-requestlist.previews.dev.synapse.org/?appId=synapse.org",
      url
    );
  }

  @Test
  public void testGetOneSageURLWithStackHost() {
    String[][] hostToUrl = {
      { "www.synapse.org", "https://accounts.synapse.org/?appId=synapse.org" },
      {
        "staging.synapse.org",
        "https://staging.accounts.synapse.org/?appId=staging.synapse.org",
      },
      {
        "dev.synapse.org",
        "https://dev.accounts.synapse.org/?appId=dev.synapse.org",
      },
      {
        "some-other-host.example.com",
        "https://accounts.synapse.org/?appId=synapse.org",
      },
    };
    for (String[] mapping : hostToUrl) {
      when(mockGWTWrapper.getHostName()).thenReturn(mapping[0]);

      // call under test
      assertEquals(mapping[1], oneSageUtils.getOneSageURL());
    }
  }
}
