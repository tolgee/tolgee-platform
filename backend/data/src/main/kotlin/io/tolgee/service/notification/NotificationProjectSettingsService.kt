package io.tolgee.service.notification

import io.tolgee.component.enabledFeaturesProvider.EnabledFeaturesProvider
import io.tolgee.constants.Feature
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.response.ProjectDTO
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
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
  private val enabledFeaturesProvider: EnabledFeaturesProvider,
) {
  fun getAll(user: UserAccount): List<ProjectNotificationSettings> {
    val stored = notificationSettingsService.getProjectSettings(user.id)
    return projectService.findAllPermitted(user).map { project ->
      val projectId = project.id!!
      val recipient = workRecipients.loadOne(projectId, user.id, SettingsSnapshot.PERMISSIONS_ONLY)
      val getsGitAlerts = getsGitAlerts(project)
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
            if (it == NotificationTypeGroup.GIT_INTEGRATION) return@filter getsGitAlerts
            recipient?.canReceive(it)
              ?: (it !in SettingsSnapshot.SUMMARY_GROUPS)
          },
        stored = stored[projectId],
      )
    }
  }

  private fun getsGitAlerts(project: ProjectDTO): Boolean {
    if (project.scopes.none { Scope.GIT_MANAGE in it.expand() }) return false
    val organizationId = projectService.findDto(project.id!!)?.organizationOwnerId
    return enabledFeaturesProvider.isFeatureEnabled(organizationId, Feature.GIT_INTEGRATION)
  }
}

class ProjectNotificationSettings(
  val projectId: Long,
  val projectName: String,
  /** The languages the person can edit or review, the base language first. */
  val availableLanguages: List<LanguageDto>,
  val availableGroups: List<NotificationTypeGroup>,
  val stored: ProjectNotificationRule?,
)
