package io.tolgee.service.notification

import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationOverrides
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup

data class ProjectNotificationRule(
  val muted: Boolean = false,
  val languageIds: List<Long>? = null,
  val overrides: NotificationOverrides? = null,
)

class SettingsSnapshot(
  private val globalOff: Set<Triple<Long, NotificationTypeGroup, NotificationChannel>>,
  private val projectRuleByUser: Map<Long, ProjectNotificationRule>,
) {
  fun isEnabled(
    userId: Long,
    group: NotificationTypeGroup,
    channel: NotificationChannel,
    hasProjectEdit: Boolean,
  ): Boolean {
    if (Triple(userId, group, channel) in globalOff) return false
    if (group == NotificationTypeGroup.ACCOUNT_SECURITY) return true
    val rule = projectRuleByUser[userId] ?: return isOnByDefault(group, channel, hasProjectEdit)
    if (rule.muted) return false
    rule.overrides
      ?.get(group.name)
      ?.get(channel.name)
      ?.let { return it }
    return isOnByDefault(group, channel, hasProjectEdit)
  }

  fun notificationLanguageIds(
    userId: Long,
    defaultIds: Set<Long>,
  ): Set<Long> {
    val chosen = projectRuleByUser[userId]?.languageIds ?: return defaultIds
    return defaultIds.intersect(chosen.toSet())
  }

  companion object {
    /** For callers that read only permissions: no settings are loaded or applied. */
    val PERMISSIONS_ONLY = SettingsSnapshot(emptySet(), emptyMap())

    val WORK_GROUPS = NotificationType.WORK_TYPES.map { it.group }.toSet()

    fun isOnByDefault(
      group: NotificationTypeGroup,
      channel: NotificationChannel,
      hasProjectEdit: Boolean,
    ): Boolean {
      if (channel == NotificationChannel.EMAIL && group in WORK_GROUPS) return hasProjectEdit
      return true
    }
  }
}
