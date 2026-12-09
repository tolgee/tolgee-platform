package io.tolgee.service.notification.summary

import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.notifications.SummaryFrequency
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.runSentryCatching
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import java.sql.Timestamp
import java.time.Duration
import java.time.ZoneId
import java.util.Date

@Component
class SummaryScheduler(
  private val tolgeeProperties: TolgeeProperties,
  private val jdbcTemplate: JdbcTemplate,
  private val batchJobService: BatchJobService,
  private val currentDateProvider: CurrentDateProvider,
  private val lockingProvider: LockingProvider,
  private val schedulingManager: SchedulingManager,
  private val transactionManager: PlatformTransactionManager,
) {
  private val notificationsProperties get() = tolgeeProperties.notifications

  var pageSize = PAGE_SIZE

  @EventListener(ApplicationReadyEvent::class)
  fun schedule() {
    if (!notificationsProperties.summaryEnabled) return
    schedulingManager.scheduleWithFixedDelay(
      ::startDueSummaries,
      Duration.ofMillis(notificationsProperties.summaryCheckIntervalInMs),
    )
  }

  fun startDueSummaries() {
    lockingProvider.withLockingIfFree(LOCK_NAME, Duration.ofMillis(notificationsProperties.summaryCheckIntervalInMs)) {
      runSentryCatching {
        do {
          val handled = executeInNewTransaction(transactionManager) { startDueSummariesPage() }
        } while (handled == pageSize)
      }
    }
  }

  /** Every handled person gets a `next_summary_at` after now, so the next page reads other people. */
  private fun startDueSummariesPage(): Int {
    val now = currentDateProvider.date
    val due = findDue(now)
    moveNextSummaryTimes(due, now)
    startSummaryEmails(due.filter { isOnTime(it.nextSummaryAt, now) }.map { it.userId })
    return due.size
  }

  private fun moveNextSummaryTimes(
    due: List<DuePerson>,
    now: Date,
  ) {
    jdbcTemplate.batchUpdate(
      "update user_account set next_summary_at = ? where id = ?",
      due,
      due.size,
    ) { ps, person ->
      ps.setTimestamp(1, SummaryScheduleCalculator.next(person.frequency, person.zone, now)?.let { Timestamp(it.time) })
      ps.setLong(2, person.userId)
    }
  }

  private fun startSummaryEmails(userIds: List<Long>) {
    if (userIds.isEmpty()) return
    batchJobService.startJob(
      request = NotificationEmailRequest(userIds.map { NotificationEmailTarget(userId = it) }),
      type = BatchJobType.NOTIFICATION_EMAIL,
      isHidden = true,
    )
  }

  private fun isOnTime(
    nextSummaryAt: Date?,
    now: Date,
  ): Boolean {
    if (nextSummaryAt == null) return false
    return nextSummaryAt.time >= now.time - MAX_DELAY_TO_STILL_SEND.toMillis()
  }

  private fun findDue(now: Date): List<DuePerson> =
    jdbcTemplate.query(
      """
      select ua.id, ua.summary_frequency, up.time_zone, ua.next_summary_at
      from user_account ua
      left join user_preferences up on up.user_account_id = ua.id
      where ua.id in (select c.user_id from notification_summary_counter c where c.number > 0)
        and ua.summary_frequency <> 'OFF' and ua.deleted_at is null and ua.disabled_at is null
        and (ua.next_summary_at is null or ua.next_summary_at <= ?)
      order by ua.id
      limit ?
      """,
      { rs, _ ->
        DuePerson(
          userId = rs.getLong("id"),
          frequency = SummaryFrequency.valueOf(rs.getString("summary_frequency")),
          zone = SummaryScheduleService.zoneOf(rs.getString("time_zone")),
          nextSummaryAt = rs.getTimestamp("next_summary_at")?.let { Date(it.time) },
        )
      },
      Timestamp(now.time),
      pageSize,
    )

  private class DuePerson(
    val userId: Long,
    val frequency: SummaryFrequency,
    val zone: ZoneId,
    val nextSummaryAt: Date?,
  )

  companion object {
    const val PAGE_SIZE = 1000
    private const val LOCK_NAME = "notification_summary_scheduler_lock"

    private val MAX_DELAY_TO_STILL_SEND = Duration.ofHours(1)
  }
}
