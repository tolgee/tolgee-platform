package io.tolgee.service.notification

import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.model.UserAccount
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
      ProjectNotificationSettings(
        projectId = projectId,
        projectName = project.name ?: "",
        availableLanguages =
          languageService
            .getProjectLanguages(projectId)
            .filter { recipient?.canWorkIn(it.id) == true }
            .sortedWith(compareBy({ !it.base }, { it.tag })),
        availableGroups =
          NotificationTypeGroup.entries.filter {
            recipient?.canReceive(it)
              ?: (it !in SettingsSnapshot.SUMMARY_GROUPS)
          },
        stored = stored[projectId],
      )
    }
  }
}

class ProjectNotificationSettings(
  val projectId: Long,
  val projectName: String,
  /** The languages the person can edit or review, the base language first. */
  val availableLanguages: List<LanguageDto>,
  val availableGroups: List<NotificationTypeGroup>,
  val stored: NotificationProjectSetting?,
)
