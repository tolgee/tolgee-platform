package io.tolgee.service.notification

import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup

data class ProjectNotificationRule(
  val muted: Boolean = false,
  val languageIds: List<Long>? = null,
  val overrides: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>? = null,
)

class SettingsSnapshot(
  private val globalValues: Map<Triple<Long, NotificationTypeGroup, NotificationChannel>, Boolean>,
  private val projectRuleByUser: Map<Long, ProjectNotificationRule>,
) {
  fun isEnabled(
    userId: Long,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
  ): Boolean {
    val global = globalValues[Triple(userId, group, channel)] ?: isOnByDefault(group, channel)
    // a project can turn summary emails on
    if (!global && !isSummaryEmail(group, channel)) return false
    if (group == NotificationTypeGroup.ACCOUNT_SECURITY) return true
    val rule = projectRuleByUser[userId] ?: return global
    if (rule.muted) return false
    return rule.overrides?.get(group)?.get(channel) ?: global
  }

  fun notificationLanguageIds(
    userId: Long,
    defaultIds: Set<Long>,
  ): Set<Long> {
    val chosen = projectRuleByUser[userId]?.languageIds ?: return defaultIds
    return defaultIds.intersect(chosen.toSet())
  }

  fun mentionsOn(userId: Long) =
    NotificationChannel.entries.any { isEnabled(userId, NotificationTypeGroup.MENTIONS, it) }

  companion object {
    val PERMISSIONS_ONLY = SettingsSnapshot(emptyMap(), emptyMap())

    val WORK_GROUPS = NotificationType.WORK_TYPES.map { it.group }.toSet()

    val SUMMARY_GROUPS = WORK_GROUPS

    fun isSummaryEmail(
      group: NotificationTypeGroup,
      channel: NotificationChannel,
    ) = channel == NotificationChannel.EMAIL && group in SUMMARY_GROUPS

    fun isOnByDefault(
      group: NotificationTypeGroup,
      channel: NotificationChannel,
    ): Boolean = !isSummaryEmail(group, channel)
  }
}
