package org.sagebionetworks.web.unitserver.servlet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.sagebionetworks.web.server.servlet.ClientLogScrubber;

public class ClientLogScrubberTest {

  @Test
  public void removesQueryAndFragmentFromAbsoluteUrls() {
    assertEquals(
      "see https://s3.amazonaws.com/bucket/f.txt done",
      ClientLogScrubber.scrub(
        "see https://s3.amazonaws.com/bucket/f.txt?X-Amz-Signature=abc#frag done"
      )
    );
    assertEquals(
      "(http://localhost:8888/Portal/log)",
      ClientLogScrubber.scrub("(http://localhost:8888/Portal/log#secret)")
    );
  }

  @Test
  public void replacesRouteTokensInAbsoluteUrls() {
    assertEquals(
      "No route https://www.synapse.org/PasswordResetSignedToken:{token} here",
      ClientLogScrubber.scrub(
        "No route https://www.synapse.org/PasswordResetSignedToken:abc123?x=1 here"
      )
    );
  }

  @Test
  public void replacesEmails() {
    assertEquals(
      "user {email} failed; also {email}",
      ClientLogScrubber.scrub(
        "user jane.doe+x@example.co.uk failed; also JANE%40Example.org"
      )
    );
    assertEquals(
      "SELECT * FROM syn123 WHERE email = '{email}'",
      ClientLogScrubber.scrub("SELECT * FROM syn123 WHERE email = 'a@b.com'")
    );
  }

  @Test
  public void replacesJwts() {
    assertEquals(
      "Authorization: {token} and {token}",
      ClientLogScrubber.scrub(
        "Authorization: Bearer eyJhbGc.eyJzdWIi.sig-_x and eyJa.eyJb.c"
      )
    );
  }

  @Test
  public void leavesOtherTextUnchanged() {
    String text = "Error in syn123 at https://www.synapse.org/Synapse/files";
    assertEquals(text, ClientLogScrubber.scrub(text));
  }

  @Test
  public void keepsDollarSignsAndBackslashesInReplacements() {
    // Without quoting, Java reads $1 and \ in replacement text as a group reference and an escape
    assertEquals(
      "https://x.org/a$1b\\c",
      ClientLogScrubber.scrub("https://x.org/a$1b\\c?sig=1")
    );
  }

  @Test
  public void nullStaysNull() {
    assertNull(ClientLogScrubber.scrub(null));
  }

  @Test(timeout = 2000)
  public void longInputsAreFast() {
    // None of these hold anything to scrub, so each comes back unchanged
    for (String input : new String[] {
      "x".repeat(100_000),
      "a.".repeat(50_000),
      "eyJ".repeat(30_000),
      "https://".repeat(10_000),
    }) {
      assertEquals(input, ClientLogScrubber.scrub(input));
    }
  }
}
