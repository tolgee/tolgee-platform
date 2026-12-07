package io.tolgee.service.notification.work

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.util.Date

@Repository
class NotificationPendingRepository(
  private val jdbcTemplate: JdbcTemplate,
) {
  fun insertPendingRevision(
    revisionId: Long,
    projectId: Long,
    createdAt: Date,
  ) {
    jdbcTemplate.update(
      """
      insert into notification_pending_revision (revision_id, project_id, created_at)
      values (?, ?, ?)
      on conflict do nothing
      """,
      revisionId,
      projectId,
      Timestamp(createdAt.time),
    )
  }
}
