package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.notifications.NotificationType
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import io.tolgee.util.runSentryCatching
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import java.sql.Timestamp
import java.time.Duration

@Component
class NotificationCleaner(
  private val tolgeeProperties: TolgeeProperties,
  private val jdbcTemplate: JdbcTemplate,
  private val currentDateProvider: CurrentDateProvider,
  private val lockingProvider: LockingProvider,
  private val schedulingManager: SchedulingManager,
  private val transactionManager: PlatformTransactionManager,
) : Logging {
  private val notificationsProperties get() = tolgeeProperties.notifications

  var batchSize = BATCH_SIZE

  @EventListener(ApplicationReadyEvent::class)
  fun schedule() {
    if (!notificationsProperties.cleanupEnabled) return
    schedulingManager.scheduleWithFixedDelay(::cleanup, Duration.ofMillis(notificationsProperties.cleanupIntervalInMs))
  }

  fun cleanup() {
    lockingProvider.withLockingIfFree(LOCK_NAME, Duration.ofHours(1)) {
      runSentryCatching {
        val now = currentDateProvider.date.toInstant()
        val items = deleteInBatches(DELETE_ITEMS, Timestamp.from(now - MEMORY_MAX_AGE))
        val ended = deleteInBatches(DELETE_ENDED_WORK, Timestamp.from(now - ENDED_WORK_MAX_AGE))
        val read = deleteInBatches(DELETE_OTHER_READ, Timestamp.from(now - READ_MAX_AGE))
        val unread = deleteInBatches(DELETE_OTHER, Timestamp.from(now - UNREAD_MAX_AGE))
        val reviewDays = deleteInBatches(DELETE_REVIEW_DAYS, Timestamp.from(now - REVIEW_DAY_MAX_AGE))
        logger.info(
          "Notification cleanup deleted $items memory rows, $ended ended work notifications, " +
            "${read + unread} other notifications and $reviewDays review days",
        )
      }
    }
  }

  private fun deleteInBatches(
    sql: String,
    cutoff: Timestamp,
  ): Int {
    var total = 0
    do {
      val deleted = executeInNewTransaction(transactionManager) { jdbcTemplate.update(sql, cutoff, batchSize) }
      total += deleted
    } while (deleted == batchSize)
    return total
  }

  companion object {
    const val BATCH_SIZE = 10_000
    private const val LOCK_NAME = "notification_cleanup_lock"
    private val MEMORY_MAX_AGE = Duration.ofDays(30)
    private val ENDED_WORK_MAX_AGE = Duration.ofDays(14)
    private val READ_MAX_AGE = Duration.ofDays(14)
    private val UNREAD_MAX_AGE = Duration.ofDays(90)
    private val REVIEW_DAY_MAX_AGE = Duration.ofDays(90)

    /**
     * A row older than the oldest open notification and the oldest summary counter of its project and type
     * gives the same count as no row. Rows older than the maximum age go in any case.
     */
    private val DELETE_ITEMS = """
      with oldest_open as (
        select project_id, type, min(since) as since from (
          select project_id, type, started_at as since from notification
          where ended_at is null and type in ${NotificationType.WORK_TYPES_SQL}
          union all
          select project_id, type, since from notification_summary_counter
        ) open_since
        group by project_id, type
      )
      delete from notification_item where ctid in (
        select i.ctid from notification_item i
        left join oldest_open o on o.project_id = i.project_id and o.type = i.type
        where i.last_added_at < ? or o.since is null or i.last_added_at < o.since
        limit ?
      )
    """

    private const val DELETE_ENDED_WORK = """
      delete from notification where id in (select id from notification where ended_at < ? limit ?)
    """

    private val DELETE_OTHER_READ = """
      delete from notification where id in (
        select id from notification
        where seen and updated_at < ? and type not in ${NotificationType.WORK_TYPES_SQL}
        limit ?
      )
    """

    private val DELETE_OTHER = """
      delete from notification where id in (
        select id from notification where updated_at < ? and type not in ${NotificationType.WORK_TYPES_SQL} limit ?
      )
    """

    private const val DELETE_REVIEW_DAYS = """
      delete from notification_review_day where ctid in (
        select ctid from notification_review_day where day < cast(? as date) limit ?
      )
    """
  }
}
