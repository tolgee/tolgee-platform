package io.tolgee.hateoas.notification

import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.work.WorkNotificationKeys
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.service.notification.work.WorkRecipients
import org.springframework.stereotype.Component

@Component
class WorkNotificationEnhancer(
  private val workRecipients: WorkRecipients,
  private val languageService: LanguageService,
  private val workNotificationKeys: WorkNotificationKeys,
) : NotificationEnhancer {
  override fun enhanceNotifications(notifications: Map<Notification, NotificationModel>) {
    notifications.entries
      .filter { it.key.type in NotificationType.WORK_TYPES }
      .groupBy { it.key.project!!.id }
      .forEach { (projectId, entries) ->
        val userId = entries.first().key.user.id
        val recipients = workRecipients.load(projectId, userId).associateBy { it.userId }
        val languages = languageService.getProjectLanguages(projectId)
        val tags = languages.associate { it.id to it.tag }
        val countedLanguageIds = workNotificationKeys.getLanguageIds(userId, projectId, entries.map { it.key.id })
        entries.forEach { (source, target) ->
          val counted = countedLanguageIds[source.id].orEmpty()
          target.languages =
            languages
              .filter { it.id in counted }
              .map { NotificationLanguageModel(it.id, it.tag, it.name, it.flagEmoji) }
          target.link =
            WorkNotificationLink.of(
              type = source.type,
              projectId = projectId,
              notificationId = source.id,
              languageTags = recipients[source.user.id]?.workLanguageIds?.mapNotNull { tags[it] }.orEmpty(),
              reasons = source.reasonCounts?.keys.orEmpty(),
            )
        }
      }
  }
}
