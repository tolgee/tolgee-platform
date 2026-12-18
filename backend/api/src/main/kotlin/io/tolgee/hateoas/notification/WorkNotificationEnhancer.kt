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
        val userId = entries.map { it.key.user.id }.distinct().single()
        val recipient = workRecipients.loadOne(projectId, userId)
        val languages = languageService.getProjectLanguages(projectId)
        val notificationIds = entries.map { it.key.id }
        val flagLanguageIds = recipient?.let { workNotificationKeys.getFlagLanguageIds(it, notificationIds) }.orEmpty()
        entries.forEach { (source, target) ->
          val flagged = flagLanguageIds[source.id].orEmpty()
          target.languages =
            languages
              .filter { it.id in flagged }
              .map { NotificationLanguageModel(it.id, it.tag, it.name, it.flagEmoji) }
          val linkLanguageIds = flagged.ifEmpty { recipient?.workLanguageIds.orEmpty() }
          target.link =
            WorkNotificationLink.of(projectId, source.id, WorkNotificationLink.languageTags(languages, linkLanguageIds))
        }
      }
  }
}
