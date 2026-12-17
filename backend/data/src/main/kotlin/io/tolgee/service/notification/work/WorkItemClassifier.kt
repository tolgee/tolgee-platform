package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.Metrics
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.enums.TranslationSuggestionState
import io.tolgee.model.enums.aiReview.AiReviewStatus
import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.WorkReason
import io.tolgee.repository.notification.DueItem
import io.tolgee.service.translation.CommentMentions
import io.tolgee.util.Logging
import io.tolgee.util.getLongOrNull
import io.tolgee.util.logger
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.ResultSet

@Component
class WorkItemClassifier(
  private val jdbcTemplate: JdbcTemplate,
  private val metrics: Metrics,
) : Logging {
  fun classify(
    items: List<DueItem>,
    flags: ProjectFlags,
  ): List<ClassifiedItem> {
    if (items.isEmpty()) return emptyList()
    val states = loadStates(items)
    val threads = loadThreads(items)
    return items
      .mapNotNull { item -> classifySafely(item, states[item.id], flags, threads)?.let { item to it } }
      .groupBy({ it.second }, { it.first })
      .map { (work, pending) -> work.toClassifiedItem(pending) }
  }

  private fun classifySafely(
    item: DueItem,
    state: ItemState?,
    flags: ProjectFlags,
    threads: Map<Long, Set<Long>>,
  ): Work? {
    try {
      return classify(item, state, flags, threads)
    } catch (e: Exception) {
      logger.error("Cannot classify pending notification item ${item.id}, dropping it", e)
      Sentry.captureException(e)
      metrics.workNotificationDroppedCounter("classify").increment()
      return null
    }
  }

  private fun classify(
    item: DueItem,
    state: ItemState?,
    flags: ProjectFlags,
    threads: Map<Long, Set<Long>>,
  ): Work? {
    if (state == null) return null
    if (item.type == NotificationType.COMMENT_ADDED.name) return classifyComment(item, state, threads)
    if (!state.keyExists) return null
    return when (item.type) {
      NotificationType.NEW_KEYS.name ->
        Work(
          type = NotificationType.NEW_KEYS,
          itemId = item.keyId,
          languageId = KEY_LEVEL_LANGUAGE_ID,
          audience = NotificationAudience.EDIT,
          reason = null,
        )
      NotificationType.TRANSLATIONS_TO_CHECK.name -> classifyTranslation(item, state, flags)
      NotificationType.SUGGESTIONS.name -> classifySuggestion(item, state)
      else -> null
    }
  }

  private fun classifyTranslation(
    item: DueItem,
    state: ItemState,
    flags: ProjectFlags,
  ): Work? {
    val languageId = state.languageId ?: return null
    if (!state.languageExists) return null
    if (state.text.isNullOrEmpty()) return clearedAsNewKey(item, languageId)
    val reason = reason(state, languageId, flags) ?: return null
    return Work(
      type = NotificationType.TRANSLATIONS_TO_CHECK,
      itemId = item.itemId,
      languageId = languageId,
      audience = audienceOf(reason),
      reason = reason,
    )
  }

  private fun clearedAsNewKey(
    item: DueItem,
    languageId: Long,
  ): Work? {
    if (!item.cleared) return null
    return Work(
      type = NotificationType.NEW_KEYS,
      itemId = item.keyId,
      languageId = languageId,
      audience = NotificationAudience.EDIT,
      reason = null,
    )
  }

  private fun reason(
    state: ItemState,
    languageId: Long,
    flags: ProjectFlags,
  ): WorkReason? {
    if (state.outdated) return WorkReason.OUTDATED
    if (state.aiReviewStatus == AiReviewStatus.APPROVED && state.translationState == TranslationState.REVIEWED) {
      return null
    }
    if (state.openQaIssue && flags.isQaOn(languageId)) return WorkReason.QA_ISSUE
    if (state.aiReviewStatus in LOW_SCORE_STATUSES) return WorkReason.LOW_SCORE
    if (state.translationState == TranslationState.TRANSLATED && languageId != flags.baseLanguageId) {
      return WorkReason.NOT_REVIEWED
    }
    return null
  }

  private fun audienceOf(reason: WorkReason): NotificationAudience =
    when (reason) {
      WorkReason.NOT_REVIEWED -> NotificationAudience.REVIEW
      WorkReason.OUTDATED, WorkReason.QA_ISSUE, WorkReason.LOW_SCORE -> NotificationAudience.EDIT
    }

  private fun classifySuggestion(
    item: DueItem,
    state: ItemState,
  ): Work? {
    val languageId = state.languageId ?: return null
    if (!state.languageExists || state.suggestionState != TranslationSuggestionState.ACTIVE) return null
    return Work(
      type = NotificationType.SUGGESTIONS,
      itemId = item.itemId,
      languageId = languageId,
      audience = NotificationAudience.ACCEPT,
      reason = null,
    )
  }

  /** Comments count in every branch, so the key may live in any branch that is not deleted. */
  private fun classifyComment(
    item: DueItem,
    state: ItemState,
    threads: Map<Long, Set<Long>>,
  ): Work? {
    val languageId = state.languageId ?: return null
    if (!state.commentExists || !state.languageExists) return null
    return Work(
      type = NotificationType.COMMENT_ADDED,
      itemId = item.itemId,
      languageId = languageId,
      audience = NotificationAudience.WORK,
      reason = null,
      threadUserIds = threads[item.itemId].orEmpty(),
    )
  }

  private fun loadThreads(items: List<DueItem>): Map<Long, Set<Long>> {
    val commentIds = items.filter { it.type == NotificationType.COMMENT_ADDED.name }.map { it.itemId }
    if (commentIds.isEmpty()) return emptyMap()
    return jdbcTemplate
      .query(
        """
        select c.id, c.text, e.author_id as earlier_author_id, e.text as earlier_text
        from translation_comment c
        left join translation_comment e on e.translation_id = c.translation_id and e.id < c.id
        where c.id = any(?)
        """,
        {
          rs,
          _,
          ->
          ThreadRow(
            rs.getLong("id"),
            rs.getString("text"),
            rs.getLongOrNull("earlier_author_id"),
            rs.getString("earlier_text"),
          )
        },
        commentIds.toTypedArray(),
      ).groupBy { it.commentId }
      .mapValues { (_, rows) ->
        CommentMentions.threadUserIds(
          rows.first().text,
          rows.filter { it.earlierText != null }.map { it.earlierAuthorId to it.earlierText!! },
        )
      }
  }

  private class ThreadRow(
    val commentId: Long,
    val text: String,
    val earlierAuthorId: Long?,
    val earlierText: String?,
  )

  private fun loadStates(items: List<DueItem>): Map<Long, ItemState> =
    jdbcTemplate
      .query(
        """
        select i.pending_id,
          k.id is not null and k.deleted_at is null
            and (k.branch_id is null or (b.is_default and b.deleted_at is null)) as key_exists,
          c.id is not null and k.id is not null and k.deleted_at is null
            and (b.id is null or b.deleted_at is null) as comment_exists,
          coalesce(t.language_id, s.language_id, ct.language_id) as language_id,
          l.id is not null and l.deleted_at is null as language_exists,
          t.text, t.state, coalesce(t.outdated, false) as outdated, r.status as ai_review_status,
          exists (
            select 1 from translation_qa_issue q where q.translation_id = t.id and q.state = 'OPEN'
          ) as open_qa_issue,
          s.state as suggestion_state
        from unnest(?::bigint[], ?::text[], ?::bigint[], ?::bigint[]) as i(pending_id, type, item_id, key_id)
        left join key k on k.id = i.key_id
        left join branch b on b.id = k.branch_id
        left join translation t on i.type = 'TRANSLATIONS_TO_CHECK' and t.id = i.item_id
        left join translation_ai_review r on r.translation_id = t.id
        left join translation_suggestion s on i.type = 'SUGGESTIONS' and s.id = i.item_id
        left join translation_comment c on i.type = 'COMMENT_ADDED' and c.id = i.item_id
        left join translation ct on ct.id = c.translation_id
        left join language l on l.id = coalesce(t.language_id, s.language_id, ct.language_id)
        """,
        { rs, _ -> rs.getLong("pending_id") to toItemState(rs) },
        items.map { it.id }.toTypedArray(),
        items.map { it.type }.toTypedArray(),
        items.map { it.itemId }.toTypedArray(),
        items.map { it.keyId }.toTypedArray(),
      ).toMap()

  private fun toItemState(rs: ResultSet) =
    ItemState(
      keyExists = rs.getBoolean("key_exists"),
      commentExists = rs.getBoolean("comment_exists"),
      languageId = rs.getLongOrNull("language_id"),
      languageExists = rs.getBoolean("language_exists"),
      text = rs.getString("text"),
      stateOrdinal = rs.getObject("state") as Int?,
      outdated = rs.getBoolean("outdated"),
      aiReviewStatusName = rs.getString("ai_review_status"),
      openQaIssue = rs.getBoolean("open_qa_issue"),
      suggestionStateName = rs.getString("suggestion_state"),
    )

  /** Raw enum values are parsed on use, inside the per-item error handling, so one bad row drops only its item. */
  private class ItemState(
    val keyExists: Boolean,
    val commentExists: Boolean,
    val languageId: Long?,
    val languageExists: Boolean,
    val text: String?,
    private val stateOrdinal: Int?,
    val outdated: Boolean,
    private val aiReviewStatusName: String?,
    val openQaIssue: Boolean,
    private val suggestionStateName: String?,
  ) {
    val translationState get() = stateOrdinal?.let { TranslationState.entries[it] }
    val aiReviewStatus get() = aiReviewStatusName?.let { AiReviewStatus.valueOf(it) }
    val suggestionState get() = suggestionStateName?.let { TranslationSuggestionState.valueOf(it) }
  }

  private data class Work(
    val type: NotificationType,
    val itemId: Long,
    val languageId: Long,
    val audience: NotificationAudience,
    val reason: WorkReason?,
    val threadUserIds: Set<Long> = emptySet(),
  ) {
    fun toClassifiedItem(pending: List<DueItem>) =
      ClassifiedItem(
        type = type,
        itemId = itemId,
        languageId = languageId,
        audience = audience,
        reason = reason,
        authorIds = pending.filter { it.systemActor == null }.mapNotNull { it.authorId }.toSet(),
        hasSystemActor = pending.any { it.systemActor != null },
        threadUserIds = threadUserIds,
      )
  }

  companion object {
    private val LOW_SCORE_STATUSES = setOf(AiReviewStatus.BELOW_THRESHOLD, AiReviewStatus.SCORE_ONLY_FAIL)
  }
}

data class ClassifiedItem(
  val type: NotificationType,
  val itemId: Long,
  val languageId: Long,
  val audience: NotificationAudience,
  val reason: WorkReason?,
  val authorIds: Set<Long>,
  val hasSystemActor: Boolean,
  val threadUserIds: Set<Long> = emptySet(),
)
