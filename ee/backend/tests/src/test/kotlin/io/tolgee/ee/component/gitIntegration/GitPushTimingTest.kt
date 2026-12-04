package io.tolgee.ee.component.gitIntegration

import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.gitIntegration.GitPushSchedule.DAILY
import io.tolgee.model.gitIntegration.GitPushSchedule.HOURLY
import io.tolgee.model.gitIntegration.GitPushSchedule.MANUAL
import io.tolgee.model.gitIntegration.GitPushSchedule.QUIET
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.Date

class GitPushTimingTest {
  private val t0 = 1_800_000_000_000L

  private fun at(minutes: Int) = Date(t0 + minutes * 60_000L)

  private class Case(
    val name: String,
    val schedule: GitPushSchedule,
    val pendingSince: Int?,
    val lastPushedAt: Int?,
    val lastFailedAt: Int?,
    val failedAttempts: Int,
    val now: Int,
    val expected: Int?,
  )

  private val cases =
    listOf(
      Case("manual never", MANUAL, 0, null, null, 0, 0, null),
      Case("quiet after 15 min", QUIET, 0, null, null, 0, 0, 15),
      Case("later change moves it", QUIET, 0, null, null, 0, 10, 25),
      Case("capped an hour after the first change", QUIET, 0, null, null, 0, 50, 60),
      Case("first change, nothing pending yet", QUIET, null, null, null, 0, 0, 15),
      Case("hourly keeps its distance", HOURLY, 0, -20, null, 0, 0, 40),
      Case("hourly long after the last push", HOURLY, 0, -300, null, 0, 0, 15),
      Case("hourly never pushed", HOURLY, 0, null, null, 0, 0, 15),
      Case("daily keeps its distance", DAILY, 0, -60, null, 0, 0, 1380),
      Case("first failure", QUIET, -120, null, 0, 1, 1, 5),
      Case("second failure", QUIET, -120, null, 0, 2, 1, 15),
      Case("third and later failures", QUIET, -120, null, 0, 5, 1, 60),
      Case("retry already over", QUIET, 0, null, -90, 1, 0, 15),
    )

  @Test
  fun `gives the time of the next push`() {
    cases.forEach { case ->
      val result =
        GitPushTiming.nextPushAt(
          now = at(case.now),
          schedule = case.schedule,
          pendingSince = case.pendingSince?.let { at(it) },
          lastPushedAt = case.lastPushedAt?.let { at(it) },
          lastFailedAt = case.lastFailedAt?.let { at(it) },
          failedAttempts = case.failedAttempts,
        )
      assertThat(result).describedAs(case.name).isEqualTo(case.expected?.let { at(it) })
    }
  }

  @Test
  fun `steps back after failures`() {
    assertThat(GitPushTiming.retryAt(at(0), 1)).isEqualTo(at(5))
    assertThat(GitPushTiming.retryAt(at(0), 2)).isEqualTo(at(15))
    assertThat(GitPushTiming.retryAt(at(0), 3)).isEqualTo(at(60))
    assertThat(GitPushTiming.retryAt(at(0), 9)).isEqualTo(at(60))
  }
}
