package io.tolgee.service.notification.work

import io.tolgee.model.notifications.NotificationAudience
import io.tolgee.model.notifications.NotificationType
import io.tolgee.repository.notification.NotificationRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.util.Date

@Component
class WorkNotificationKeys(
  private val jdbcTemplate: JdbcTemplate,
  private val workRecipients: WorkRecipients,
  private val notificationRepository: NotificationRepository,
) {
  fun getKeyIds(
    userId: Long,
    notificationId: Long,
  ): List<Long> {
    val projectId = notificationRepository.findByIdAndUserId(notificationId, userId)?.project?.id ?: return emptyList()
    val recipient = workRecipients.loadOne(projectId, userId) ?: return emptyList()
    return jdbcTemplate
      .queryForList(
        "select distinct k.key_id $COUNTED_ITEMS where n.id = ? and k.key_id is not null and $INCLUDED",
        Long::class.java,
        notificationId,
        *includedArgs(recipient),
      ).filterNotNull()
  }

  fun getFlagLanguageIds(
    recipient: WorkRecipient,
    notificationIds: Collection<Long>,
  ): Map<Long, Set<Long>> {
    return jdbcTemplate
      .query(
        """
        select distinct n.id, i.language_id $COUNTED_WINDOW
        where n.id = any(?::bigint[]) and n.user_id = ? and i.type <> 'NEW_KEYS' and $INCLUDED_BY_ITEM
        """,
        { rs, _ -> rs.getLong(1) to rs.getLong(2) },
        notificationIds.toTypedArray(),
        recipient.userId,
        *includedArgs(recipient),
      ).groupBy({ it.first }, { it.second })
      .mapValues { it.value.toSet() }
  }

  fun getSummaryKeyIds(
    userId: Long,
    projectId: Long,
    type: NotificationType,
    from: Date,
    to: Date,
  ): List<Long> {
    val recipient = workRecipients.loadOne(projectId, userId) ?: return emptyList()
    return jdbcTemplate
      .queryForList(
        """
        select distinct k.key_id from notification_item i $ITEM_KEYS
        where i.project_id = ? and i.type = ? and i.last_added_at >= ? and i.last_added_at <= ?
          and i.skipped_summary_user_id is distinct from ? and k.key_id is not null and $INCLUDED
        """,
        Long::class.java,
        projectId,
        type.name,
        Timestamp(from.time),
        Timestamp(to.time),
        userId,
        *includedArgs(recipient),
      ).filterNotNull()
  }

  /** Pass these last: they fill the `?` of [INCLUDED] or [INCLUDED_BY_ITEM], which must be the last predicate of the query. */
  private fun includedArgs(recipient: WorkRecipient): Array<Any> {
    val languageLists: List<Any> = NotificationAudience.entries.map { recipient.languageIdsOf(it).toTypedArray() }
    return (listOf<Any>(recipient.chosenEditLanguageIds.isNotEmpty()) + languageLists).toTypedArray()
  }

  companion object {
    /** The key and language of each memory row `i`, as `k`. */
    private const val ITEM_KEYS = """
      left join translation t on i.type = 'TRANSLATIONS_TO_CHECK' and t.id = i.item_id
      left join translation_suggestion s on i.type = 'SUGGESTIONS' and s.id = i.item_id
      left join translation_comment c on i.type = 'COMMENT_ADDED' and c.id = i.item_id
      left join translation ct on ct.id = c.translation_id
      cross join lateral (
        select
          case i.type
            when 'NEW_KEYS' then i.item_id
            when 'TRANSLATIONS_TO_CHECK' then t.key_id
            when 'COMMENT_ADDED' then ct.key_id
            else s.key_id
          end as key_id,
          case i.type
            when 'NEW_KEYS' then i.language_id
            else coalesce(t.language_id, s.language_id, ct.language_id)
          end as language_id
      ) k
    """

    private const val COUNTED_WINDOW = """
      from notification n
      join notification_item i on i.project_id = n.project_id and i.type = n.type
        and i.last_added_at >= n.started_at
        and (n.ended_at is null or i.last_added_at <= n.ended_at)
        and i.skipped_user_id is distinct from n.user_id
    """

    private const val COUNTED_ITEMS = "$COUNTED_WINDOW $ITEM_KEYS"

    private val INCLUDED = includedSql("i.audience", "k.language_id")

    private val INCLUDED_BY_ITEM = includedSql("i.audience", "i.language_id")

    /** [WorkRecipient.includes] applied in SQL; the language lists come from the recipient, see [includedArgs]. */
    private fun includedSql(
      audience: String,
      languageId: String,
    ) = NotificationAudience.entries.joinToString(
      separator = " or ",
      prefix = "(($languageId = $KEY_LEVEL_LANGUAGE_ID and ?) or ",
      postfix = ")",
    ) { "($audience = '${it.name}' and $languageId = any(?::bigint[]))" }
  }
}
