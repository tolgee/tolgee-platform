package io.tolgee.unit.util

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.tolgee.testing.assert
import io.tolgee.util.runSentryCatching
import io.tolgee.util.runSentryRethrowing
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.slf4j.LoggerFactory

class SentryUtilTest {
  @Test
  fun `runSentryCatching swallows the exception and logs it`() {
    val logger = LoggerFactory.getLogger("io.tolgee.util.SentryCatching") as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)
    val thrown = IllegalStateException("boom")
    try {
      runSentryCatching { throw thrown }
    } finally {
      logger.detachAppender(appender)
    }
    val event = appender.list.single()
    event.level.assert.isEqualTo(Level.WARN)
    event.throwableProxy.message.assert
      .isEqualTo("boom")
  }

  @Test
  fun `runSentryRethrowing rethrows the same exception`() {
    val thrown = IllegalStateException("boom")
    val caught = assertThrows<IllegalStateException> { runSentryRethrowing { throw thrown } }
    caught.assert.isSameAs(thrown)
  }

  @Test
  fun `runSentryRethrowing returns the block's value`() {
    runSentryRethrowing { 42 }.assert.isEqualTo(42)
  }
}
