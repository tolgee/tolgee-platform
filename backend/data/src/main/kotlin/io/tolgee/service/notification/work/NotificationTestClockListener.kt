package io.tolgee.service.notification.work

import io.tolgee.development.OnDateForced
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.util.Date

/**
 * Pending times written while the test clock was ahead would stay in the future after it moves back or is
 * released, and the project would wait until then.
 */
@Component
class NotificationTestClockListener(
  private val jdbcTemplate: JdbcTemplate,
) {
  @EventListener
  fun onDateForced(event: OnDateForced) {
    val now = Timestamp((event.value ?: Date()).time)
    jdbcTemplate.update("update notification_pending_revision set created_at = ? where created_at > ?", now, now)
    jdbcTemplate.update(
      """
      update notification_pending_item
      set created_at = least(created_at, ?), recheck_after = least(recheck_after, ?),
        flag_wait_since = least(flag_wait_since, ?)
      where created_at > ? or recheck_after > ? or flag_wait_since > ?
      """,
      now,
      now,
      now,
      now,
      now,
      now,
    )
  }
}
