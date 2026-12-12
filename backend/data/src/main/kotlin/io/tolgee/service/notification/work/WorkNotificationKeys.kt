package io.tolgee.service.notification.work

import io.tolgee.model.notifications.NotificationAudience
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.sql.Timestamp
import java.util.Date

@Component
class WorkNotificationKeys(
  private val jdbcTemplate: JdbcTemplate,
  private val workRecipients: WorkRecipients,
) {
  fun getKeyIds(
    userId: Long,
    notificationId: Long,
  ): List<Long> {
    val projectId =
      jdbcTemplate
        .queryForList(
          "select project_id from notification where id = ? and user_id = ?",
          Long::class.java,
          notificationId,
          userId,
        ).singleOrNull() ?: return emptyList()
    val recipient = workRecipients.load(projectId, userId).singleOrNull() ?: return emptyList()
    return jdbcTemplate
      .queryForList(
        """
      select distinct k.key_id
      from notification n
      join notification_item i on i.project_id = n.project_id and i.type = n.type
        and i.last_added_at >= n.started_at
        and (n.ended_at is null or i.last_added_at <= n.ended_at)
        and i.skipped_user_id is distinct from n.user_id
      left join translation t on i.type = 'TRANSLATIONS_TO_CHECK' and t.id = i.item_id
      left join translation_suggestion s on i.type = 'SUGGESTIONS' and s.id = i.item_id
      cross join lateral (
        select
          case i.type when 'NEW_KEYS' then i.item_id when 'TRANSLATIONS_TO_CHECK' then t.key_id else s.key_id end
            as key_id,
          case i.type when 'NEW_KEYS' then i.language_id else coalesce(t.language_id, s.language_id) end
            as language_id
      ) k
      where n.id = ? and k.key_id is not null and ${includedSql("i.audience", "k.language_id")}
      """,
        Long::class.java,
        notificationId,
        *includedArgs(recipient),
      ).filterNotNull()
  }

  fun getSummaryKeyIds(
    userId: Long,
    projectId: Long,
    from: Date,
    to: Date,
  ): List<Long> {
    val recipient = workRecipients.load(projectId, userId).singleOrNull() ?: return emptyList()
    return jdbcTemplate
      .queryForList(
        """
      select distinct i.item_id from notification_item i
      where i.project_id = ? and i.type = 'NEW_KEYS' and i.last_added_at >= ? and i.last_added_at <= ?
        and i.skipped_summary_user_id is distinct from ?
        and ${includedSql("i.audience", "i.language_id")}
      """,
        Long::class.java,
        projectId,
        Timestamp(from.time),
        Timestamp(to.time),
        userId,
        *includedArgs(recipient),
      ).filterNotNull()
  }

  /** [WorkRecipient.includes] applied in SQL; the language lists come from the recipient, see [includedArgs]. */
  private fun includedSql(
    audience: String,
    languageId: String,
  ) = NotificationAudience.entries.joinToString(
    separator = " or ",
    prefix = "(($languageId = $KEY_LEVEL_LANGUAGE_ID and ?) or ",
    postfix = ")",
  ) { "($audience = '${it.name}' and $languageId = any(?::bigint[]))" }

  private fun includedArgs(recipient: WorkRecipient): Array<Any> {
    val languageLists: List<Any> = NotificationAudience.entries.map { recipient.languageIdsOf(it).toTypedArray() }
    return (listOf<Any>(recipient.chosenEditLanguageIds.isNotEmpty()) + languageLists).toTypedArray()
  }
}
