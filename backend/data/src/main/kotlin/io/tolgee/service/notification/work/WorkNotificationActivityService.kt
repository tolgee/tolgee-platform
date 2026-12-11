package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.notifications.NotificationType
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
        update user_account u set last_web_activity_at = ? from prev where u.id = ?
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
    if (closed) keepOnlyNewestEnded("closed.id = ?", notificationId)
    return closed
  }

  private fun closeOpen(
    userId: Long,
    now: Date,
  ) {
    jdbcTemplate.update(
      "update notification set ended_at = ? where user_id = ? and ended_at is null and type in " +
        NotificationType.WORK_TYPES_SQL,
      Timestamp(now.time),
      userId,
    )
    keepOnlyNewestEnded(
      "closed.user_id = ? and closed.ended_at = ? and closed.type in ${NotificationType.WORK_TYPES_SQL}",
      userId,
      Timestamp(now.time),
    )
  }

  private fun keepOnlyNewestEnded(
    closedFilter: String,
    vararg args: Any,
  ) {
    jdbcTemplate.update(
      """
      delete from notification older using notification closed
      where $closedFilter
        and older.user_id = closed.user_id and older.project_id = closed.project_id and older.type = closed.type
        and older.ended_at is not null and older.id <> closed.id
      """,
      *args,
    )
  }
}
