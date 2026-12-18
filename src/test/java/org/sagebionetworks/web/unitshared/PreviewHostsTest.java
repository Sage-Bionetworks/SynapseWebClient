package org.sagebionetworks.web.unitshared;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.sagebionetworks.web.shared.PreviewHosts;

public class PreviewHostsTest {

  @Test
  public void testGetPreviewIdWithWebClientHost() {
    assertEquals(
      "requestlist",
      PreviewHosts.getPreviewId("requestlist.previews.dev.synapse.org")
    );
    assertEquals(
      "abc",
      PreviewHosts.getPreviewId("abc.previews.dev.synapse.org")
    );
    assertEquals(
      "a234567890123456",
      PreviewHosts.getPreviewId("a234567890123456.previews.dev.synapse.org")
    );
  }

  @Test
  public void testGetPreviewIdWithAccountsHost() {
    assertEquals(
      "requestlist",
      PreviewHosts.getPreviewId("accounts-requestlist.previews.dev.synapse.org")
    );
  }

  @Test
  public void testGetPreviewIdWithUpperCaseHost() {
    assertEquals(
      "abc",
      PreviewHosts.getPreviewId("Accounts-ABC.Previews.Dev.Synapse.Org")
    );
  }

  @Test
  public void testGetPreviewIdWithNonPreviewHost() {
    String[] hosts = {
      null,
      "",
      "www.synapse.org",
      "synapse.org",
      "staging.synapse.org",
      "tst.synapse.org",
      "dev.synapse.org",
      "accounts.synapse.org",
      "dev.accounts.synapse.org",
      "adknowledgeportal.synapse.org",
      "localhost",
      "127.0.0.1",
      "previews.dev.synapse.org",
      "ab.previews.dev.synapse.org",
      "a2345678901234567.previews.dev.synapse.org",
      "1abc.previews.dev.synapse.org",
      "ab-c.previews.dev.synapse.org",
      "accounts-.previews.dev.synapse.org",
      "x.abc.previews.dev.synapse.org",
      "abc.previews.dev.synapse.org.example.com",
      "abc.previews.dev.synapse.organization",
      "abc.previewsxdev.synapse.org",
    };
    for (String host : hosts) {
      assertNull(host, PreviewHosts.getPreviewId(host));
      assertFalse(host, PreviewHosts.isPreviewHost(host));
    }
  }

  @Test
  public void testIsPreviewHostWithPreviewHost() {
    assertTrue(PreviewHosts.isPreviewHost("abc.previews.dev.synapse.org"));
    assertTrue(
      PreviewHosts.isPreviewHost("accounts-abc.previews.dev.synapse.org")
    );
  }

  @Test
  public void testGetAccountsOrigin() {
    assertEquals(
      "https://accounts-requestlist.previews.dev.synapse.org",
      PreviewHosts.getAccountsOrigin("requestlist")
    );
  }
}
