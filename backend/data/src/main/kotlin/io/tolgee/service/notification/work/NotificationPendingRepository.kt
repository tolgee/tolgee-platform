package io.tolgee.service.notification.work

import io.tolgee.model.batch.BatchJobStatus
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

  fun deleteAllByProjectId(projectId: Long) {
    jdbcTemplate.update("delete from notification_pending_revision where project_id = ?", projectId)
    jdbcTemplate.update("delete from notification_pending_item where project_id = ?", projectId)
  }

  fun deletePendingRevision(revisionId: Long) {
    jdbcTemplate.update("delete from notification_pending_revision where revision_id = ?", revisionId)
  }

  fun deletePendingRevisions(revisionIds: Collection<Long>) {
    if (revisionIds.isEmpty()) return
    jdbcTemplate.update(
      "delete from notification_pending_revision where revision_id = any(?)",
      revisionIds.toTypedArray(),
    )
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
      select project_id, min(created_at) as oldest, max(created_at) as newest, count(*) as revisions
      from notification_pending_revision
      where project_id = any(?)
      group by project_id
      """,
      { rs, _ ->
        ProjectPendingTimes(
          projectId = rs.getLong("project_id"),
          oldest = Date(rs.getTimestamp("oldest").time),
          newest = Date(rs.getTimestamp("newest").time),
          revisions = rs.getLong("revisions"),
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
  fun expandRevisionsPage(
    projectId: Long,
    revisionIds: List<Long>,
    after: ExpansionCursor,
    pageSize: Int,
    now: Date,
  ): ExpandedPage =
    NamedParameterJdbcTemplate(jdbcTemplate).queryForObject(
      """
      with page as (
        select me.activity_revision_id as revision_id, me.entity_class, me.entity_id, me.revision_type,
          me.modifications, me.branch_id
        from activity_modified_entity me
        where me.activity_revision_id = any(cast(:revisionIds as bigint[]))
        and (me.activity_revision_id, me.entity_class, me.entity_id) > (:cursorRevisionId, :cursorClass, :cursorId)
        order by me.activity_revision_id, me.entity_class, me.entity_id
        limit :pageSize
      ),
      kept as (
        select * from page
        where page.revision_type <> 2
        and (
          page.entity_class = 'TranslationComment'
          or page.branch_id is null
          or page.branch_id = (
            select b.id from branch b
            where b.project_id = :projectId and b.is_default and b.deleted_at is null
          )
        )
      ),
      items as (
        select k.revision_id, 'NEW_KEYS' as type, k.entity_id as item_id, k.entity_id as key_id,
          $KEY_LEVEL_LANGUAGE_ID::bigint as language_id, false as cleared
        from kept k
        where k.entity_class = 'Key'
        and (
          k.revision_type = 0
          or (k.modifications -> 'deletedAt' ->> 'new' is null and k.modifications -> 'deletedAt' ->> 'old' is not null)
        )
        union all
        select k.revision_id, 'TRANSLATIONS_TO_CHECK', k.entity_id, t.key_id, t.language_id,
          coalesce(k.modifications -> 'text' ->> 'new', '') = ''
            and coalesce(k.modifications -> 'text' ->> 'old', '') <> ''
        from kept k
        join translation t on t.id = k.entity_id
        where k.entity_class = 'Translation'
        and (k.revision_type = 0 or jsonb_exists_any(k.modifications, array['text', 'state', 'outdated']))
        union all
        -- Imports set `outdated` with a bulk update that writes no activity, so a base text change
        -- stands for the outdated flag of the key's other translations.
        select k.revision_id, 'TRANSLATIONS_TO_CHECK', o.id, o.key_id, o.language_id, false
        from kept k
        join translation bt on bt.id = k.entity_id
        join project p on p.id = :projectId and p.base_language_id = bt.language_id
        join translation o on o.key_id = bt.key_id and o.language_id <> bt.language_id
        where k.entity_class = 'Translation' and k.revision_type = 1 and jsonb_exists(k.modifications, 'text')
        and coalesce(o.text, '') <> ''
        union all
        select k.revision_id, 'SUGGESTIONS', k.entity_id, s.key_id, s.language_id, false
        from kept k
        join translation_suggestion s on s.id = k.entity_id
        where k.entity_class = 'TranslationSuggestion' and k.revision_type = 0
        union all
        select k.revision_id, 'COMMENT_ADDED', k.entity_id, t.key_id, t.language_id, false
        from kept k
        join translation_comment c on c.id = k.entity_id
        join translation t on t.id = c.translation_id
        where k.entity_class = 'TranslationComment' and k.revision_type = 0
      ),
      inserted as (
        insert into notification_pending_item
          (project_id, type, item_id, key_id, language_id, cleared, author_id, system_actor, recheck_after, created_at)
        select :projectId, i.type, i.item_id, i.key_id, i.language_id, i.cleared, ar.author_id, ar.system_actor,
          :now, :now
        from items i
        join activity_revision ar on ar.id = i.revision_id
        returning 1
      )
      select
        (select count(*) from page) as row_count,
        last.revision_id as last_revision_id,
        last.entity_class as last_class,
        last.entity_id as last_id
      from (select 1) one
      left join (
        select revision_id, entity_class, entity_id from page
        order by revision_id desc, entity_class desc, entity_id desc limit 1
      ) last on true
      """,
      mapOf(
        "revisionIds" to revisionIds.toTypedArray(),
        "projectId" to projectId,
        "cursorRevisionId" to after.revisionId,
        "cursorClass" to after.entityClass,
        "cursorId" to after.entityId,
        "pageSize" to pageSize,
        "now" to Timestamp(now.time),
      ),
    ) { rs, _ ->
      ExpandedPage(
        rowCount = rs.getInt("row_count"),
        lastRevisionId = rs.getLongOrNull("last_revision_id"),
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

  /** Jobs the project's items wait for that are completed or whose row is gone. Loose index scan. */
  fun findEndedWaitingJobIds(projectId: Long): List<Long> =
    jdbcTemplate
      .queryForList(
        """
        with recursive w(job_id) as (
          (select waiting_for_job_id from notification_pending_item
           where project_id = ? and waiting_for_job_id is not null order by waiting_for_job_id limit 1)
          union all
          select (
            select waiting_for_job_id from notification_pending_item
            where project_id = ? and waiting_for_job_id is not null and waiting_for_job_id > w.job_id
            order by waiting_for_job_id limit 1
          )
          from w where w.job_id is not null
        )
        select w.job_id from w
        where w.job_id is not null
        and not exists (select 1 from tolgee_batch_job b where b.id = w.job_id and b.status = any(?))
        """,
        Long::class.java,
        projectId,
        projectId,
        UNFINISHED_JOB_STATUSES,
      ).filterNotNull()

  fun findUnfinishedJobs(
    projectId: Long,
    types: Collection<String>,
  ): List<Pair<Long, String>> =
    jdbcTemplate.query(
      "select id, type from tolgee_batch_job where project_id = ? and type = any(?) and status = any(?)",
      { rs, _ -> rs.getLong("id") to rs.getString("type") },
      projectId,
      types.toTypedArray(),
      UNFINISHED_JOB_STATUSES,
    )

  fun findDueItems(
    projectId: Long,
    now: Date,
    endedJobIds: List<Long>,
    limit: Int,
  ): List<DueItem> =
    jdbcTemplate.query(
      """
      select i.id, i.type, i.item_id, i.key_id, i.language_id, i.created_at, i.flag_wait_since,
        i.cleared, i.author_id, i.system_actor,
        coalesce(t.qa_checks_stale, false) as qa_stale,
        exists (
          select 1 from translation_ai_review r
          where r.translation_id = t.id and (r.status = 'PENDING' or r.re_review_requested)
        ) as ai_review_pending
      from notification_pending_item i
      left join translation t on i.type = 'TRANSLATIONS_TO_CHECK' and t.id = i.item_id
      where i.project_id = ?
      and (i.recheck_after <= ? or i.waiting_for_job_id = any(?))
      order by i.id
      limit ?
      """,
      { rs, _ ->
        DueItem(
          id = rs.getLong("id"),
          type = rs.getString("type"),
          itemId = rs.getLong("item_id"),
          keyId = rs.getLong("key_id"),
          languageId = rs.getLong("language_id"),
          createdAt = Date(rs.getTimestamp("created_at").time),
          flagWaitSince = rs.getTimestamp("flag_wait_since")?.let { Date(it.time) },
          qaStale = rs.getBoolean("qa_stale"),
          aiReviewPending = rs.getBoolean("ai_review_pending"),
          cleared = rs.getBoolean("cleared"),
          authorId = rs.getLongOrNull("author_id"),
          systemActor = rs.getString("system_actor"),
        )
      },
      projectId,
      Timestamp(now.time),
      endedJobIds.toTypedArray(),
      limit,
    )

  fun setJobWaits(waits: List<JobWait>) {
    if (waits.isEmpty()) return
    jdbcTemplate.update(
      """
      update notification_pending_item i
      set waiting_for_job_id = v.job_id, recheck_after = cast(v.limit_at as timestamp), flag_wait_since = null
      from unnest(?::bigint[], ?::bigint[], ?::text[]) as v(id, job_id, limit_at)
      where i.id = v.id
      """,
      waits.map { it.id }.toTypedArray(),
      waits.map { it.jobId }.toTypedArray(),
      waits.map { Timestamp(it.limitAt.time).toString() }.toTypedArray(),
    )
  }

  fun setFlagWaits(waits: List<FlagWait>) {
    if (waits.isEmpty()) return
    jdbcTemplate.update(
      """
      update notification_pending_item i
      set waiting_for_job_id = null, flag_wait_since = cast(v.since as timestamp),
        recheck_after = cast(v.recheck_after as timestamp)
      from unnest(?::bigint[], ?::text[], ?::text[]) as v(id, since, recheck_after)
      where i.id = v.id
      """,
      waits.map { it.id }.toTypedArray(),
      waits.map { Timestamp(it.since.time).toString() }.toTypedArray(),
      waits.map { Timestamp(it.recheckAfter.time).toString() }.toTypedArray(),
    )
  }

  fun deleteItems(ids: List<Long>) {
    if (ids.isEmpty()) return
    jdbcTemplate.update("delete from notification_pending_item where id = any(?)", ids.toTypedArray())
  }

  /** The earliest `recheck_after` of each project. Loose index scan over the recheck index. */
  fun findEarliestRechecks(): List<ProjectRecheck> =
    jdbcTemplate.query(
      """
      with recursive p(id) as (
        (select project_id from notification_pending_item where recheck_after is not null
         order by project_id limit 1)
        union all
        select (
          select project_id from notification_pending_item
          where recheck_after is not null and project_id > p.id order by project_id limit 1
        )
        from p where p.id is not null
      )
      select p.id as project_id,
        (select min(recheck_after) from notification_pending_item i
         where i.project_id = p.id and i.recheck_after is not null) as earliest
      from p where p.id is not null
      """,
    ) { rs, _ ->
      ProjectRecheck(rs.getLong("project_id"), Date(rs.getTimestamp("earliest").time))
    }

  /** Projects with an item waiting for a completed or missing job. Loose index scan over the waiting index. */
  fun findProjectIdsWithEndedJobWaits(): Set<Long> =
    jdbcTemplate
      .queryForList(
        """
        with recursive w(project_id, job_id) as (
          (select project_id, waiting_for_job_id from notification_pending_item
           where waiting_for_job_id is not null order by project_id, waiting_for_job_id limit 1)
          union all
          select n.project_id, n.waiting_for_job_id
          from w cross join lateral (
            select project_id, waiting_for_job_id from notification_pending_item
            where waiting_for_job_id is not null and (project_id, waiting_for_job_id) > (w.project_id, w.job_id)
            order by project_id, waiting_for_job_id limit 1
          ) n
        )
        select distinct w.project_id from w
        where not exists (select 1 from tolgee_batch_job b where b.id = w.job_id and b.status = any(?))
        """,
        Long::class.java,
        UNFINISHED_JOB_STATUSES,
      ).filterNotNull()
      .toSet()

  data class DueItem(
    val id: Long,
    val type: String,
    val itemId: Long,
    val keyId: Long,
    val languageId: Long,
    val createdAt: Date,
    val flagWaitSince: Date?,
    val qaStale: Boolean,
    val aiReviewPending: Boolean,
    val cleared: Boolean,
    val authorId: Long?,
    val systemActor: String?,
  )

  data class FlagWait(
    val id: Long,
    val since: Date,
    val recheckAfter: Date,
  )

  data class JobWait(
    val id: Long,
    val jobId: Long,
    val limitAt: Date,
  )

  data class ProjectRecheck(
    val projectId: Long,
    val earliest: Date,
  )

  data class ExpandedPage(
    val rowCount: Int,
    val lastRevisionId: Long?,
    val lastEntityClass: String?,
    val lastEntityId: Long?,
  )

  /** Expansion goes in (revision, entity class, entity id) order; [START] is before every row. */
  data class ExpansionCursor(
    val revisionId: Long,
    val entityClass: String,
    val entityId: Long,
  ) {
    companion object {
      val START = ExpansionCursor(Long.MIN_VALUE, "", Long.MIN_VALUE)
    }
  }

  data class ProjectPendingTimes(
    val projectId: Long,
    val oldest: Date,
    val newest: Date,
    val revisions: Long,
  )

  companion object {
    private val UNFINISHED_JOB_STATUSES =
      BatchJobStatus.entries
        .filter { !it.completed }
        .map { it.name }
        .toTypedArray()
  }
}
