package io.tolgee.service.notification.work

import io.tolgee.util.getLongOrNull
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

  fun deletePendingRevision(revisionId: Long) {
    jdbcTemplate.update("delete from notification_pending_revision where revision_id = ?", revisionId)
  }

  fun findPendingRevisions(
    projectId: Long,
    limit: Int,
  ): List<PendingRevision> =
    jdbcTemplate.query(
      """
      select revision_id, project_id, cursor_entity_class, cursor_entity_id
      from notification_pending_revision
      where project_id = ?
      order by created_at, revision_id
      limit ?
      """,
      { rs, _ ->
        PendingRevision(
          revisionId = rs.getLong("revision_id"),
          projectId = rs.getLong("project_id"),
          cursorEntityClass = rs.getString("cursor_entity_class"),
          cursorEntityId = rs.getLongOrNull("cursor_entity_id"),
        )
      },
      projectId,
      limit,
    )

  /** Loose index scan: one index lookup per project, not a scan of all pending rows. */
  fun findProjectIdsWithPendingRevisions(): List<Long> =
    jdbcTemplate
      .queryForList(
        """
      with recursive p(id) as (
        (select project_id from notification_pending_revision order by project_id limit 1)
        union all
        select (
          select project_id from notification_pending_revision
          where project_id > p.id order by project_id limit 1
        )
        from p where p.id is not null
      )
      select id from p where id is not null
      """,
        Long::class.java,
      ).filterNotNull()

  fun findPendingTimes(projectIds: List<Long>): List<ProjectPendingTimes> {
    if (projectIds.isEmpty()) return emptyList()
    return jdbcTemplate.query(
      """
      select project_id, min(created_at) as oldest, max(created_at) as newest
      from notification_pending_revision
      where project_id = any(?)
      group by project_id
      """,
      { rs, _ ->
        ProjectPendingTimes(
          projectId = rs.getLong("project_id"),
          oldest = Date(rs.getTimestamp("oldest").time),
          newest = Date(rs.getTimestamp("newest").time),
        )
      },
      projectIds.toTypedArray(),
    )
  }

  fun findBlockedProjectIds(
    projectIds: List<Long>,
    failedAfter: Date,
  ): Set<Long> {
    if (projectIds.isEmpty()) return emptySet()
    return jdbcTemplate
      .queryForList(
        """
        select distinct project_id from tolgee_batch_job
        where type = 'NOTIFICATION_WORK' and project_id = any(?)
        and (status in ('PENDING', 'RUNNING') or (status = 'FAILED' and updated_at > ?))
        """,
        Long::class.java,
        projectIds.toTypedArray(),
        Timestamp(failedAfter.time),
      ).filterNotNull()
      .toSet()
  }

  data class ProjectPendingTimes(
    val projectId: Long,
    val oldest: Date,
    val newest: Date,
  )
}
