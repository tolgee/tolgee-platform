package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.util.Logging
import io.tolgee.util.getLongOrNull
import io.tolgee.util.logger
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.util.Date

/** Counts each work item once per person, using the shared memory in `notification_item`. */
@Component
class WorkNotificationCounter(
  private val jdbcTemplate: JdbcTemplate,
  private val workRecipients: WorkRecipients,
  private val currentDateProvider: CurrentDateProvider,
) : Logging {
  fun countPage(
    run: WorkRun,
    items: List<ClassifiedItem>,
  ) {
    if (items.isEmpty()) return
    loadRunData(run)
    val now = currentDateProvider.date
    val memory = loadMemory(run.projectId, items)
    val counted = linkedMapOf<List<Any>, MemoryRow>()
    items.forEach { item ->
      val row = countSafely(run, item, memory[item.type.name to item.itemId].orEmpty(), now) ?: return@forEach
      counted[row.key] = row
      memory.merge(row.type to row.itemId, listOf(row)) { old, new -> old.filter { it.key != row.key } + new }
    }
    upsertMemory(run.projectId, counted.values.toList(), now)
  }

  private fun countSafely(
    run: WorkRun,
    item: ClassifiedItem,
    previous: List<MemoryRow>,
    now: Date,
  ): MemoryRow? {
    try {
      val row = memoryRowOf(run, item, previous, now)
      addToRunCounts(run, item, previous)
      return row
    } catch (e: Exception) {
      logger.error("Cannot count work item ${item.type} ${item.itemId}, dropping it", e)
      Sentry.captureException(e)
      return null
    }
  }

  private fun addToRunCounts(
    run: WorkRun,
    item: ClassifiedItem,
    previous: List<MemoryRow>,
    now: Date,
  ): MemoryRow {
    val newFor =
      run.recipients!!.values.filter {
        item.type.group in it.inAppGroups &&
          it.includes(item) &&
          isSomebodyElsesChange(item, it.userId) &&
          !hasItem(run, it.userId, item, previous)
      }
    val row =
      MemoryRow(
        type = item.type.name,
        itemId = item.itemId,
        languageId = rowLanguageId(item),
        audience = item.audience,
        lastAddedAt = now,
        skippedUserId = skippedUserId(run, item, previous),
      )
    newFor.forEach { run.add(it.userId, item.type, item.reason?.name) }
    return row
  }

  private fun memoryRowOf(
    run: WorkRun,
    item: ClassifiedItem,
    previous: List<MemoryRow>,
    now: Date,
  ) = MemoryRow(
    type = item.type.name,
    itemId = item.itemId,
    languageId = rowLanguageId(item),
    audience = item.audience,
    lastAddedAt = now,
    skippedUserId = skippedAuthor(item) { hasBellItem(run, it, item, previous) },
    skippedSummaryUserId = skippedAuthor(item) { hasSummaryItem(run, it, item, previous) },
  )

  private fun isSomebodyElsesChange(
    item: ClassifiedItem,
    userId: Long,
  ): Boolean = item.hasSystemActor || item.authorIds.any { it != userId }

  private fun skippedUserId(
    run: WorkRun,
    item: ClassifiedItem,
    previous: List<MemoryRow>,
  ): Long? {
    if (item.hasSystemActor) return null
    val author = item.authorIds.singleOrNull() ?: return null
    if (hasItem(run, author, item, previous)) return null
    return author
  }

  private fun hasItem(
    run: WorkRun,
    userId: Long,
    item: ClassifiedItem,
    previous: List<MemoryRow>,
  ): Boolean {
    val recipient = run.recipients!![userId] ?: return false
    val startedAt = run.startedAt(userId, item.type)
    return previous.any { row ->
      row.skippedUserId != userId &&
        !row.lastAddedAt.before(startedAt) &&
        recipient.includes(row.audience, includedLanguageId(row, item))
    }
  }

  private fun includedLanguageId(
    row: MemoryRow,
    item: ClassifiedItem,
  ): Long {
    if (row.languageId != LANGUAGE_OF_ITEM || item.type == NotificationType.NEW_KEYS) return row.languageId
    return item.languageId
  }

  private fun rowLanguageId(item: ClassifiedItem): Long {
    if (item.type == NotificationType.NEW_KEYS) return item.languageId
    return LANGUAGE_OF_ITEM
  }

  private fun userTypeDates(
    sql: String,
    projectId: Long,
  ): MutableMap<Pair<Long, NotificationType>, Date> =
    jdbcTemplate
      .query(
        sql,
        { rs, _ ->
          (rs.getLong("user_id") to NotificationType.valueOf(rs.getString("type"))) to Date(rs.getTimestamp("at").time)
        },
        projectId,
      ).toMap()
      .toMutableMap()

  private fun loadRunData(run: WorkRun) {
    if (run.isLoaded) return
    run.recipients = workRecipients.load(run.projectId).associateBy { it.userId }
    run.openStartedAt =
      jdbcTemplate
        .query(
          """
          select user_id, type, started_at from notification
          where project_id = ? and ended_at is null and type in ${WorkNotificationWriter.WORK_TYPES_SQL}
          """,
          { rs, _ ->
            (rs.getLong("user_id") to NotificationType.valueOf(rs.getString("type"))) to
              Date(rs.getTimestamp("started_at").time)
          },
          run.projectId,
        ).toMap()
        .toMutableMap()
  }

  private fun loadMemory(
    projectId: Long,
    items: List<ClassifiedItem>,
  ): MutableMap<Pair<String, Long>, List<MemoryRow>> {
    val pairs = items.map { it.type.name to it.itemId }.distinct()
    return jdbcTemplate
      .query(
        """
        select n.type, n.item_id, n.language_id, n.audience, n.last_added_at, n.skipped_user_id
        from unnest(?::text[], ?::bigint[]) as p(type, item_id)
        join notification_item n on n.project_id = ? and n.type = p.type and n.item_id = p.item_id
        """,
        { rs, _ ->
          MemoryRow(
            type = rs.getString("type"),
            itemId = rs.getLong("item_id"),
            languageId = rs.getLong("language_id"),
            audience = NotificationAudience.valueOf(rs.getString("audience")),
            lastAddedAt = Date(rs.getTimestamp("last_added_at").time),
            skippedUserId = rs.getObject("skipped_user_id") as Long?,
          )
        },
        pairs.map { it.first }.toTypedArray(),
        pairs.map { it.second }.toTypedArray(),
        projectId,
      ).groupBy { it.type to it.itemId }
      .toMutableMap()
  }

  private fun upsertMemory(
    projectId: Long,
    rows: List<MemoryRow>,
    now: Date,
  ) {
    if (rows.isEmpty()) return
    jdbcTemplate.update(
      """
      insert into notification_item (project_id, type, item_id, language_id, audience, last_added_at, skipped_user_id)
      select ?, u.type, u.item_id, u.language_id, u.audience, ?, u.skipped_user_id
      from unnest(?::text[], ?::bigint[], ?::bigint[], ?::text[], ?::bigint[])
        as u(type, item_id, language_id, audience, skipped_user_id)
      on conflict (project_id, type, item_id, language_id, audience) do update
      set last_added_at = excluded.last_added_at, skipped_user_id = excluded.skipped_user_id
      """,
      projectId,
      Timestamp(now.time),
      rows.map { it.type }.toTypedArray(),
      rows.map { it.itemId }.toTypedArray(),
      rows.map { it.languageId }.toTypedArray(),
      rows.map { it.audience.name }.toTypedArray(),
      rows.map { it.skippedUserId }.toTypedArray(),
    )
  }

  private data class MemoryRow(
    val type: String,
    val itemId: Long,
    val languageId: Long,
    val audience: NotificationAudience,
    val lastAddedAt: Date,
    val skippedUserId: Long?,
  ) {
    val key get() = listOf(type, itemId, languageId, audience)
  }
}
