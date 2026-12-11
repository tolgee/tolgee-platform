package io.tolgee.service.notification.work

import io.tolgee.constants.Feature
import io.tolgee.repository.qa.LanguageQaConfigRepository
import io.tolgee.service.language.LanguageService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Component

@Component
class NotificationProjectFlags(
  private val projectService: ProjectService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val languageQaConfigRepository: LanguageQaConfigRepository,
  private val languageService: LanguageService,
) {
  fun load(projectId: Long): ProjectFlags {
    val project = projectService.getDto(projectId)
    val qaOn = project.useQaChecks && projectFeatureGuard.isFeatureEnabled(Feature.QA_CHECKS, project)
    return ProjectFlags(
      qaOn = qaOn,
      qaDisabledLanguageIds = qaDisabledLanguageIds(projectId, qaOn),
      baseLanguageId = languageService.getProjectBaseLanguage(projectId).id,
    )
  }

  private fun qaDisabledLanguageIds(
    projectId: Long,
    qaOn: Boolean,
  ): Set<Long> {
    if (!qaOn) return emptySet()
    return languageQaConfigRepository.findDisabledLanguageIds(projectId)
  }
}

data class ProjectFlags(
  val qaOn: Boolean,
  val qaDisabledLanguageIds: Set<Long>,
  val baseLanguageId: Long,
) {
  fun isQaOn(languageId: Long): Boolean = qaOn && languageId !in qaDisabledLanguageIds
}
