package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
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
        val cutoff = Timestamp.from(currentDateProvider.date.toInstant() - MAX_AGE)
        val items = deleteInBatches(DELETE_ITEMS, cutoff)
        val ended = deleteInBatches(DELETE_ENDED_WORK, cutoff)
        val other = deleteInBatches(DELETE_OTHER, cutoff)
        logger.info(
          "Notification cleanup deleted $items memory rows, $ended ended work notifications, $other other notifications",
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

    /** Bell rows and the memory rows their links read must live equally long. */
    private val MAX_AGE = Duration.ofDays(90)

    private val SECURITY_TYPES_SQL =
      NotificationType.entries
        .filter { it.group == NotificationTypeGroup.ACCOUNT_SECURITY }
        .joinToString(", ", "(", ")") { "'${it.name}'" }

    private const val DELETE_ITEMS = """
      delete from notification_item where ctid in (select ctid from notification_item where last_added_at < ? limit ?)
    """

    private const val DELETE_ENDED_WORK = """
      delete from notification where id in (select id from notification where ended_at < ? limit ?)
    """

    private val DELETE_OTHER = """
      delete from notification where id in (
        select id from notification
        where updated_at < ? and type not in ${NotificationType.WORK_TYPES_SQL} and type not in $SECURITY_TYPES_SQL
        limit ?
      )
    """
  }
}
