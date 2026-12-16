package io.tolgee.unit.util

import io.tolgee.testing.assert
import io.tolgee.util.runSentryCatching
import io.tolgee.util.runSentryRethrowing
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SentryUtilTest {
  @Test
  fun `runSentryCatching swallows the exception`() {
    var ran = false
    runSentryCatching {
      ran = true
      throw IllegalStateException("boom")
    }
    ran.assert.isTrue()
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
