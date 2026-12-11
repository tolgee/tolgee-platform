package io.tolgee.hateoas.notification

import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.work.WorkNotificationLink
import io.tolgee.service.notification.work.WorkRecipients
import org.springframework.stereotype.Component

@Component
class WorkNotificationEnhancer(
  private val workRecipients: WorkRecipients,
  private val languageService: LanguageService,
) : NotificationEnhancer {
  override fun enhanceNotifications(notifications: Map<Notification, NotificationModel>) {
    notifications.entries
      .filter { it.key.type in NotificationType.WORK_TYPES }
      .groupBy { it.key.project!!.id }
      .forEach { (projectId, entries) ->
        val recipients =
          workRecipients
            .load(
              projectId,
              entries
                .first()
                .key.user.id,
            ).associateBy { it.userId }
        val tags = languageService.getProjectLanguages(projectId).associate { it.id to it.tag }
        entries.forEach { (source, target) ->
          target.link =
            WorkNotificationLink.of(
              type = source.type,
              projectId = projectId,
              notificationId = source.id,
              languageTags = recipients[source.user.id]?.notificationLanguageIds?.mapNotNull { tags[it] }.orEmpty(),
              reasons = source.reasonCounts?.keys.orEmpty(),
            )
        }
      }
  }
}
