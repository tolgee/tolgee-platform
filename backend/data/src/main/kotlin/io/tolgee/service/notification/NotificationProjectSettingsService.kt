package io.tolgee.service.notification

import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationProjectSetting
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.language.LanguageService
import io.tolgee.service.notification.work.WorkRecipients
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Service

@Service
class NotificationProjectSettingsService(
  private val projectService: ProjectService,
  private val languageService: LanguageService,
  private val workRecipients: WorkRecipients,
  private val notificationSettingsService: NotificationSettingsService,
) {
  fun getAll(user: UserAccount): List<ProjectNotificationSettings> {
    val stored = notificationSettingsService.getProjectSettings(user.id)
    return projectService.findAllPermitted(user).map { project ->
      val projectId = project.id!!
      val recipient = workRecipients.load(projectId, user.id, SettingsSnapshot.PERMISSIONS_ONLY).singleOrNull()
      val hasProjectEdit = recipient?.hasProjectEdit ?: false
      ProjectNotificationSettings(
        projectId = projectId,
        projectName = project.name ?: "",
        availableLanguages =
          languageService
            .getProjectLanguages(projectId)
            .filter { recipient?.canEdit(it.id) == true }
            .sortedWith(compareBy({ !it.base }, { it.tag })),
        stored = stored[projectId],
        defaults =
          CONFIGURABLE_GROUPS.associateWith { group ->
            NotificationChannel.entries.associateWith { SettingsSnapshot.isOnByDefault(group, it, hasProjectEdit) }
          },
      )
    }
  }

  companion object {
    private val CONFIGURABLE_GROUPS = NotificationTypeGroup.entries - NotificationTypeGroup.ACCOUNT_SECURITY
  }
}

class ProjectNotificationSettings(
  val projectId: Long,
  val projectName: String,
  /** The languages the person can edit, the base language first. */
  val availableLanguages: List<LanguageDto>,
  val stored: NotificationProjectSetting?,
  val defaults: Map<NotificationTypeGroup, Map<NotificationChannel, Boolean>>,
)
