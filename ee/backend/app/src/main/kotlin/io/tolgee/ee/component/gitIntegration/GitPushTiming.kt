package io.tolgee.ee.component.gitIntegration

import io.tolgee.model.gitIntegration.GitPushSchedule
import java.time.Duration
import java.util.Date

object GitPushTiming {
  val QUIET_PERIOD: Duration = Duration.ofMinutes(15)
  val QUIET_CAP: Duration = Duration.ofHours(1)

  /** The last step repeats for every later failure. */
  val RETRY_STEPS: List<Duration> = listOf(Duration.ofMinutes(5), Duration.ofMinutes(15), Duration.ofHours(1))

  private val HOURLY_DISTANCE: Duration = Duration.ofHours(1)
  private val DAILY_DISTANCE: Duration = Duration.ofHours(24)

  /** Null means no automatic push. [now] is the time of the change. */
  fun nextPushAt(
    now: Date,
    schedule: GitPushSchedule,
    pendingSince: Date?,
    lastPushedAt: Date?,
    lastFailedAt: Date?,
    failedAttempts: Int,
  ): Date? {
    if (schedule == GitPushSchedule.MANUAL) return null
    val quiet = listOfNotNull(now + QUIET_PERIOD, pendingSince?.plus(QUIET_CAP)).min()
    val distance = distanceOf(schedule)?.let { lastPushedAt?.plus(it) }
    val retry = lastFailedAt?.let { retryAt(it, failedAttempts) }
    return listOfNotNull(quiet, distance, retry).max()
  }

  /** When a failed push may be tried again. [failedAttempts] counts the failure just made. */
  fun retryAt(
    lastFailedAt: Date,
    failedAttempts: Int,
  ): Date {
    val step = (failedAttempts - 1).coerceIn(0, RETRY_STEPS.lastIndex)
    return lastFailedAt + RETRY_STEPS[step]
  }

  private fun distanceOf(schedule: GitPushSchedule): Duration? {
    return when (schedule) {
      GitPushSchedule.HOURLY -> HOURLY_DISTANCE
      GitPushSchedule.DAILY -> DAILY_DISTANCE
      GitPushSchedule.QUIET, GitPushSchedule.MANUAL -> null
    }
  }

  private operator fun Date.plus(duration: Duration) = Date(time + duration.toMillis())
}
