package io.tolgee.util

import io.sentry.Sentry
import org.slf4j.Logger
import org.slf4j.LoggerFactory

@PublishedApi
internal val sentryCatchingLogger: Logger = LoggerFactory.getLogger("io.tolgee.util.SentryCatching")

/**
 * Logs at warn, not error: the auto-installed Sentry logback integration turns error logs into Sentry
 * events, which would report every exception twice.
 */
inline fun runSentryCatching(fn: () -> Unit) {
  try {
    fn()
  } catch (e: Exception) {
    sentryCatchingLogger.warn("Caught and reported to Sentry", e)
    Sentry.captureException(e)
  }
}

inline fun <T> runSentryRethrowing(fn: () -> T): T {
  try {
    return fn()
  } catch (e: Exception) {
    Sentry.captureException(e)
    throw e
  }
}
