/**
 * Logs uncaught errors and unhandled promise rejections that GWT's handler
 * and SRC's error boundaries miss, as `swc.unhandled_error`. Sent through
 * `__swcLogClientError` (log.js), so the same scrubbing, caps and
 * DISABLE_ERROR_BOUNDARY_LOGGING flag apply.
 */
import { isModuleError } from './moduleLoadDiagnostics.js'

const EVENT_NAME = 'swc.unhandled_error'

// Not actionable ("Script error." hides cross-origin details). Like
// GlobalApplicationStateImpl.SAFE_TO_IGNORE_ERRORS; add noise seen in CloudWatch.
const IGNORED_MESSAGE_PATTERNS = [/^resizeobserver loop/i, /^script error\.?$/i]

// Errors from browser extensions say nothing about SWC
const EXTENSION_URL_PATTERN = /-extension:\/\//

function shouldLog(message, stack, filename) {
  if (!message) return false
  // moduleLoadDiagnostics.js already logs these as swc.module_load.*
  if (isModuleError(message)) return false
  if (IGNORED_MESSAGE_PATTERNS.some(re => re.test(message))) return false
  if (EXTENSION_URL_PATTERN.test(`${filename || ''} ${stack || ''}`)) {
    return false
  }
  return true
}

function logUnhandledError(message, stack, filename) {
  try {
    if (shouldLog(message, stack, filename)) {
      window.__swcLogClientError(EVENT_NAME, message, stack)
    }
  } catch {
    // Never throw from a global error listener: that would raise another error
  }
}

window.addEventListener('error', event => {
  const error = event.error
  logUnhandledError(
    (error && error.message) || event.message,
    error && error.stack,
    event.filename,
  )
})

window.addEventListener('unhandledrejection', event => {
  const reason = event.reason
  let message
  try {
    message =
      reason && typeof reason.message === 'string'
        ? reason.message
        : String(reason)
  } catch {
    message = 'Unhandled promise rejection'
  }
  logUnhandledError(message, reason && reason.stack)
})
