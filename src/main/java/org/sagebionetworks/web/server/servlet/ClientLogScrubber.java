package org.sagebionetworks.web.server.servlet;

import java.util.List;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes sensitive values from client log text. A port of SCRUB_RULES in synapse-react-client's
 * packages/synapse-react-client/src/utils/functions/clientLog.ts; keep the two in sync.
 */
public final class ClientLogScrubber {

  private record ScrubRule(
    Pattern pattern,
    Function<MatchResult, String> replace
  ) {}

  // Applied in order
  private static final List<ScrubRule> SCRUB_RULES = List.of(
    // Query strings and fragments on absolute URLs can hold S3 signatures and access tokens.
    new ScrubRule(
      Pattern.compile("https?://[^\\s'\")]+"),
      match -> match.group().replaceFirst("[?#].*", "")
    ),
    // Route tokens in absolute URLs (e.g. `https://www.synapse.org/PasswordResetSignedToken:…`) can hold signed tokens
    // that include the user's email.
    new ScrubRule(
      Pattern.compile("(https?://[^\\s/]+/[A-Za-z]+:)[^\\s'\")]*"),
      match -> match.group(1) + "{token}"
    ),
    // Email addresses, including URL-encoded ones (`%40` for `@`), are personal information. The lookbehind starts a
    // match only at the beginning of a run of email characters, which keeps long inputs fast.
    new ScrubRule(
      Pattern.compile(
        "(?<![\\w.+-])[\\w.+-]+(?:@|%40)[\\w-]+(\\.[\\w-]+)+",
        Pattern.CASE_INSENSITIVE
      ),
      match -> "{email}"
    ),
    // JWTs, with or without a "Bearer" prefix, are credentials.
    new ScrubRule(
      Pattern.compile("\\b(Bearer\\s+)?eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+"),
      match -> "{token}"
    )
  );

  private ClientLogScrubber() {}

  public static String scrub(String value) {
    if (value == null) {
      return null;
    }
    String scrubbed = value;
    for (ScrubRule rule : SCRUB_RULES) {
      scrubbed =
        rule
          .pattern()
          .matcher(scrubbed)
          .replaceAll(match ->
            Matcher.quoteReplacement(rule.replace().apply(match))
          );
    }
    return scrubbed;
  }
}
