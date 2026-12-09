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
    return loadItems(notificationId)
      .filter { recipient.includes(it.audience, it.languageId) }
      .map { it.keyId }
      .distinct()
  }

  fun getSummaryKeyIds(
    userId: Long,
    projectId: Long,
    from: Date,
    to: Date,
  ): List<Long> {
    val recipient = workRecipients.load(projectId, userId).singleOrNull() ?: return emptyList()
    return jdbcTemplate
      .query(
        """
        select i.item_id, i.audience, i.language_id from notification_item i
        where i.project_id = ? and i.type = 'NEW_KEYS' and i.last_added_at >= ? and i.last_added_at <= ?
          and i.skipped_summary_user_id is distinct from ?
        order by i.last_added_at desc
        """,
        { rs, _ ->
          Item(
            keyId = rs.getLong("item_id"),
            audience = NotificationAudience.valueOf(rs.getString("audience")),
            languageId = rs.getLong("language_id"),
          )
        },
        projectId,
        Timestamp(from.time),
        Timestamp(to.time),
        userId,
      ).filter { recipient.includes(it.audience, it.languageId) }
      .map { it.keyId }
      .distinct()
  }

  private fun loadItems(notificationId: Long): List<Item> =
    jdbcTemplate.query(
      """
      select k.key_id, i.audience, k.language_id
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
      where n.id = ? and k.key_id is not null and k.language_id is not null
      order by i.last_added_at desc
      """,
      { rs, _ ->
        Item(
          keyId = rs.getLong("key_id"),
          audience = NotificationAudience.valueOf(rs.getString("audience")),
          languageId = rs.getLong("language_id"),
        )
      },
      notificationId,
    )

  private class Item(
    val keyId: Long,
    val audience: NotificationAudience,
    val languageId: Long,
  )
}
