package io.tolgee.service.notification.work

import io.tolgee.util.getLongOrNull
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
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

  /** `rowCount` counts every row read, also the ones that make no item: the caller pages on it. */
  fun expandRevisionPageAndCountReviews(
    revision: PendingRevision,
    pageSize: Int,
    now: Date,
  ): ExpandedPage =
    NamedParameterJdbcTemplate(jdbcTemplate).queryForObject(
      """
      with page as (
        select me.entity_class, me.entity_id, me.revision_type, me.modifications, me.branch_id
        from activity_modified_entity me
        where me.activity_revision_id = :revisionId
        and (me.entity_class, me.entity_id) > (:cursorClass, :cursorId)
        order by me.entity_class, me.entity_id
        limit :pageSize
      ),
      kept as (
        select * from page
        where page.revision_type <> 2
        and (
          page.branch_id is null
          or page.branch_id = (
            select b.id from branch b
            where b.project_id = :projectId and b.is_default and b.deleted_at is null
          )
        )
      ),
      items as (
        select 'NEW_KEYS' as type, k.entity_id as item_id, k.entity_id as key_id, $KEY_LEVEL_LANGUAGE_ID::bigint as language_id,
          false as cleared
        from kept k
        where k.entity_class = 'Key'
        and (
          k.revision_type = 0
          or (k.modifications -> 'deletedAt' ->> 'new' is null and k.modifications -> 'deletedAt' ->> 'old' is not null)
        )
        union all
        select 'TRANSLATIONS_TO_CHECK', k.entity_id, t.key_id, t.language_id,
          coalesce(k.modifications -> 'text' ->> 'new', '') = ''
            and coalesce(k.modifications -> 'text' ->> 'old', '') <> ''
        from kept k
        join translation t on t.id = k.entity_id
        where k.entity_class = 'Translation'
        and (k.revision_type = 0 or jsonb_exists_any(k.modifications, array['text', 'state', 'outdated']))
        union all
        -- Imports set `outdated` with a bulk update that writes no activity, so a base text change
        -- stands for the outdated flag of the key's other translations.
        select 'TRANSLATIONS_TO_CHECK', o.id, o.key_id, o.language_id, false
        from kept k
        join translation bt on bt.id = k.entity_id
        join project p on p.id = :projectId and p.base_language_id = bt.language_id
        join translation o on o.key_id = bt.key_id and o.language_id <> bt.language_id
        where k.entity_class = 'Translation' and k.revision_type = 1 and jsonb_exists(k.modifications, 'text')
        and coalesce(o.text, '') <> ''
        union all
        select 'SUGGESTIONS', k.entity_id, s.key_id, s.language_id, false
        from kept k
        join translation_suggestion s on s.id = k.entity_id
        where k.entity_class = 'TranslationSuggestion' and k.revision_type = 0
      ),
      inserted as (
        insert into notification_pending_item
          (project_id, type, item_id, key_id, language_id, cleared, author_id, system_actor, recheck_after, created_at)
        select :projectId, i.type, i.item_id, i.key_id, i.language_id, i.cleared, ar.author_id, ar.system_actor,
          :now, :now
        from items i
        join activity_revision ar on ar.id = :revisionId
        returning 1
      )
      select
        (select count(*) from page) as row_count,
        last.entity_class as last_class,
        last.entity_id as last_id
      from (select 1) one
      left join (
        select entity_class, entity_id from page order by entity_class desc, entity_id desc limit 1
      ) last on true
      """,
      mapOf(
        "revisionId" to revision.revisionId,
        "projectId" to revision.projectId,
        "cursorClass" to (revision.cursorEntityClass ?: ""),
        "cursorId" to (revision.cursorEntityId ?: Long.MIN_VALUE),
        "pageSize" to pageSize,
        "now" to Timestamp(now.time),
      ),
    ) { rs, _ ->
      ExpandedPage(
        rowCount = rs.getInt("row_count"),
        lastEntityClass = rs.getString("last_class"),
        lastEntityId = rs.getLongOrNull("last_id"),
      )
    }!!

  fun updateCursor(
    revisionId: Long,
    entityClass: String,
    entityId: Long,
  ) {
    jdbcTemplate.update(
      "update notification_pending_revision set cursor_entity_class = ?, cursor_entity_id = ? where revision_id = ?",
      entityClass,
      entityId,
      revisionId,
    )
  }

  data class ExpandedPage(
    val rowCount: Int,
    val lastEntityClass: String?,
    val lastEntityId: Long?,
  )

  data class ProjectPendingTimes(
    val projectId: Long,
    val oldest: Date,
    val newest: Date,
  )
}
