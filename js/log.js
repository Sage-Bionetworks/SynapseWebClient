/**
 * Client-side logging to the Portal's log servlet (`POST /Portal/log`).
 *
 * Also defines `window.__swcLogClientError`, which GWT calls (see
 * SynapseJSNIUtilsImpl.logClientError) to log uncaught errors and upload
 * failures.
 */

import { fetchWithExponentialTimeout } from '@sage-bionetworks/synapse-client'

const LOG_SERVLET_PATH = 'Portal/log'
// Mirrors the fallback in synapse-react-client's getEndpoint(): if GWT
// hasn't set `window.SRC_OVERRIDE_ENDPOINT_CONFIG` yet (this module can run
// before GWT bootstraps), assume the production Portal origin. Used for both
// `GET /Portal/versions` and `POST /Portal/log` below.
const PRODUCTION_PORTAL_ENDPOINT = 'https://www.synapse.org/'
const PORTAL_VERSIONS_PATH = 'Portal/versions'

function getPortalEndpoint() {
  try {
    const override =
      window.SRC_OVERRIDE_ENDPOINT_CONFIG &&
      window.SRC_OVERRIDE_ENDPOINT_CONFIG.PORTAL
    return override || PRODUCTION_PORTAL_ENDPOINT
  } catch {
    return PRODUCTION_PORTAL_ENDPOINT
  }
}

let versionsPromise = null

/**
 * Fetch and cache `{ portalVersion, repoVersion }`.
 */
function getVersions() {
  if (!versionsPromise) {
    versionsPromise = fetch(
      `${getPortalEndpoint().replace(/\/+$/, '')}/${PORTAL_VERSIONS_PATH}`,
      { mode: 'cors', credentials: 'omit', keepalive: true },
    )
      .then(res => res.text())
      .then(text => {
        const [portalVersion, repoVersion] = text.split(',')
        return { portalVersion, repoVersion }
      })
      .catch(() => ({}))
  }
  return versionsPromise
}

const FEATURE_FLAGS_PATH = 'Portal/featureflags'
// Also turns off synapse-react-client's error-boundary logging
// (clientLog.ts), so one switch stops both SWC and SRC client error logs
const DISABLE_CLIENT_ERROR_LOGGING_FLAG = 'DISABLE_ERROR_BOUNDARY_LOGGING'

let featureFlagsPromise = null

/**
 * Fetch and cache the feature flags (AWS AppConfig, via /Portal/featureflags).
 * If they can't be fetched, no flags are set, so logging stays on.
 */
function getFeatureFlags() {
  if (!featureFlagsPromise) {
    featureFlagsPromise = fetch(
      `${getPortalEndpoint().replace(/\/+$/, '')}/${FEATURE_FLAGS_PATH}`,
      { mode: 'cors', credentials: 'omit' },
    )
      .then(res => res.json())
      .catch(() => ({}))
  }
  return featureFlagsPromise
}

// The WAF (web application firewall) returns a 429 once an IP address sends
// more than 500 log requests in 5 minutes (Synapse-Stack-Builder's
// web-acl-template.json.vpt). Retry those with exponential backoff, starting at
// 10 seconds so the request rate has time to drop back under the limit.
function postLog(url, init) {
  return fetchWithExponentialTimeout(url, init, {
    retries: 3,
    delayMs: 10_000,
  })
}

/**
 * Send one OpenTelemetry-shaped log record to the Portal's log servlet
 * (`POST /Portal/log`), which writes it to portal.log for CloudWatch Logs.
 * Timestamp is captured before the async version lookup, so it records when the
 * event happened. `keepalive` lets the request survive a page reload (e.g. the
 * one `attemptRecovery` triggers) without needing to be awaited first; a retry
 * still waiting to be sent is lost on reload.
 */
export function sendLog(eventName, severityText, body, attributes) {
  try {
    const timestamp = new Date().toISOString()
    return getVersions()
      .then(versions => {
        return postLog(
          `${getPortalEndpoint().replace(/\/+$/, '')}/${LOG_SERVLET_PATH}`,
          {
            method: 'POST',
            mode: 'cors',
            credentials: 'omit',
            keepalive: true,
            headers: {
              'Content-Type': 'application/json',
            },
            body: JSON.stringify({
              timestamp,
              severityText,
              eventName,
              body,
              attributes: {
                ...attributes,
                'synapse.portal.version': versions.portalVersion,
                'synapse.repo.version': versions.repoVersion,
              },
            }),
          },
        )
      })
      .catch(() => {})
  } catch {
    return Promise.resolve()
  }
}

// '/PasswordResetSignedToken:abc…' → '/PasswordResetSignedToken:{token}'
// '/Synapse:syn123/wiki/456'       → '/Synapse:{token}'
// '/'                              → '/'
function toUrlTemplate(href) {
  try {
    const first = new URL(href).pathname.split('/').find(Boolean) || ''
    const colon = first.indexOf(':')
    return colon === -1 ? `/${first}` : `/${first.slice(0, colon)}:{token}`
  } catch {
    return undefined
  }
}

// Log attributes for the current page: its URL template (no tokens) and domain
export function pageAttributes() {
  return {
    'url.template': toUrlTemplate(window.location.href),
    'url.domain': window.location.hostname,
  }
}

// Called from GWT (SynapseJSNIUtilsImpl.logClientError) to send uncaught errors
// and upload failures, and from unhandledErrors.js, to /Portal/log. Each
// distinct error is sent once per page load, and at most
// MAX_CLIENT_ERRORS_PER_EVENT per eventName per tab, so a
// repeating error can't flood the logs (see PLFM-9565). Counts are kept per
// eventName so one kind of error can't use up the budget for the others, and
// are stored in sessionStorage so reloading the page doesn't reset them.
// Nothing is sent while the DISABLE_ERROR_BOUNDARY_LOGGING feature flag is on.
const MAX_CLIENT_ERRORS_PER_EVENT = 25
const CLIENT_ERROR_COUNTS_KEY = 'swcClientErrorCounts'
const seenClientErrors = new Set()
const clientErrorCounts = loadClientErrorCounts()

function loadClientErrorCounts() {
  try {
    const counts = JSON.parse(sessionStorage.getItem(CLIENT_ERROR_COUNTS_KEY))
    if (counts && typeof counts === 'object') return counts
  } catch {
    // sessionStorage is unavailable or the value is corrupt: start from zero
  }
  return {}
}

function saveClientErrorCounts() {
  try {
    sessionStorage.setItem(
      CLIENT_ERROR_COUNTS_KEY,
      JSON.stringify(clientErrorCounts),
    )
  } catch {
    // sessionStorage is unavailable or full: counts still apply for this page
    // load
  }
}

// /Portal/log rejects request bodies over 64 KB, so an error that is too long
// would never be logged. Cap the message (sent twice) and the stack trace so a
// record stays well under that, about 40 KB in the worst case.
const MAX_MESSAGE_LENGTH = 1000
const MAX_STACKTRACE_LENGTH = 8000

function truncate(value, maxLength) {
  if (typeof value !== 'string' || value.length <= maxLength) return value
  return value.slice(0, maxLength) + '…[truncated]'
}

// Removes secrets from URLs in error text: drops query/fragment (e.g. S3
// signatures) and replaces route tokens with {token}. Same rules as
// CSPReportServlet.scrubReportBody.
export function scrub(value) {
  if (typeof value !== 'string') return value
  return value
    .replace(/(https?:\/\/[^\s?#'")]+)[?#][^\s'")]*/g, '$1')
    .replace(/(https?:\/\/[^\s/]+\/[A-Za-z]+:)[^\s'")]*/g, '$1{token}')
}

window.__swcLogClientError = function (eventName, message, stacktrace) {
  try {
    const scrubbedMessage = scrub(message)
    const key = `${eventName}|${scrubbedMessage}`
    const count = clientErrorCounts[eventName] || 0
    if (seenClientErrors.has(key) || count >= MAX_CLIENT_ERRORS_PER_EVENT) {
      return
    }
    seenClientErrors.add(key)
    clientErrorCounts[eventName] = count + 1
    saveClientErrorCounts()
    const loggedMessage = truncate(scrubbedMessage, MAX_MESSAGE_LENGTH)
    getFeatureFlags()
      .then(flags => {
        if (flags && flags[DISABLE_CLIENT_ERROR_LOGGING_FLAG] === true) return
        return sendLog(
          eventName,
          'ERROR',
          { message: loggedMessage },
          {
            'exception.message': loggedMessage,
            'exception.stacktrace':
              truncate(scrub(stacktrace), MAX_STACKTRACE_LENGTH) || undefined,
            ...pageAttributes(),
          },
        )
      })
      .catch(() => {})
  } catch {
    // Ignore failures here: this runs inside SWC's uncaught error handler, so
    // throwing would raise another error (and could trigger another log
    // attempt)
  }
}
