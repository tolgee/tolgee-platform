package io.tolgee.service.notification.work

import io.tolgee.Metrics
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.events.OnNotificationsChangedForUser
import io.tolgee.model.notifications.NotificationType
import org.springframework.context.ApplicationEventPublisher
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp
import java.util.Date

@Service
class WorkNotificationActivityService(
  private val tolgeeProperties: TolgeeProperties,
  private val jdbcTemplate: JdbcTemplate,
  private val currentDateProvider: CurrentDateProvider,
  private val applicationEventPublisher: ApplicationEventPublisher,
  private val metrics: Metrics,
) {
  private val notificationsProperties get() = tolgeeProperties.notifications

  @Transactional
  fun recordActivityAndEndWorkAfterAway(userId: Long) {
    val now = currentDateProvider.date
    val previous = recordActivity(userId, now) ?: return
    val wasAway = previous.at == null || previous.at.time <= now.time - notificationsProperties.awayTimeInMs
    if (wasAway) closeOpen(userId, now)
  }

  /** Null when the user does not exist. */
  private fun recordActivity(
    userId: Long,
    now: Date,
  ): PreviousActivity? =
    jdbcTemplate
      .query(
        """
        with prev as (select last_web_activity_at from user_account where id = ? for update)
        update user_account u set last_web_activity_at = greatest(prev.last_web_activity_at, ?) from prev where u.id = ?
        returning prev.last_web_activity_at
        """,
        { rs, _ -> PreviousActivity(rs.getTimestamp(1)) },
        userId,
        Timestamp(now.time),
        userId,
      ).singleOrNull()

  private class PreviousActivity(
    val at: Date?,
  )

  @Transactional
  fun closeOpen(userId: Long) = closeOpen(userId, currentDateProvider.date)

  @Transactional
  fun close(
    userId: Long,
    notificationId: Long,
  ): Boolean {
    val closed =
      jdbcTemplate.update(
        """
        update notification set ended_at = coalesce(ended_at, ?)
        where id = ? and user_id = ? and type in ${NotificationType.WORK_TYPES_SQL}
        """,
        Timestamp(currentDateProvider.date.time),
        notificationId,
        userId,
      ) > 0
    if (!closed) return false
    metrics.workNotificationEndedCounter("click").increment()
    publishWorkChanged(userId)
    return true
  }

  private fun closeOpen(
    userId: Long,
    now: Date,
  ) {
    val closed =
      jdbcTemplate.update(
        "update notification set ended_at = ? where user_id = ? and ended_at is null and type in " +
          NotificationType.WORK_TYPES_SQL,
        Timestamp(now.time),
        userId,
      )
    if (closed == 0) return
    metrics.workNotificationEndedCounter("away").increment(closed.toDouble())
    publishWorkChanged(userId)
  }

  private fun publishWorkChanged(userId: Long) {
    applicationEventPublisher.publishEvent(OnNotificationsChangedForUser(userId, workNotificationsChanged = true))
  }
}
