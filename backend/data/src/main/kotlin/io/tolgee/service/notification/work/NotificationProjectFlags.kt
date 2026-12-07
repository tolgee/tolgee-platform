package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Feature
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.repository.qa.LanguageQaConfigRepository
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Date

@Component
class NotificationProjectFlags(
  private val projectService: ProjectService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val languageQaConfigRepository: LanguageQaConfigRepository,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val currentDateProvider: CurrentDateProvider,
) {
  fun load(projectId: Long): ProjectFlags {
    val project = projectService.getDto(projectId)
    val qaOn = project.useQaChecks && projectFeatureGuard.isFeatureEnabled(Feature.QA_CHECKS, project)
    return ProjectFlags(
      qaOn = qaOn,
      qaDisabledLanguageIds = qaDisabledLanguageIds(projectId, qaOn),
      usesReviews = usesReviews(project),
    )
  }

  private fun qaDisabledLanguageIds(
    projectId: Long,
    qaOn: Boolean,
  ): Set<Long> {
    if (!qaOn) return emptySet()
    return languageQaConfigRepository.findDisabledLanguageIds(projectId)
  }

  private fun usesReviews(project: ProjectDto): Boolean {
    if (projectFeatureGuard.isFeatureEnabled(Feature.AI_REVIEW, project)) return true
    val since = Date(currentDateProvider.date.time - REVIEW_WINDOW.toMillis())
    return notificationPendingRepository.countReviewsSince(project.id, since) >= MIN_HUMAN_REVIEWS
  }

  companion object {
    private val REVIEW_WINDOW = Duration.ofDays(90)
    private const val MIN_HUMAN_REVIEWS = 10
  }
}

data class ProjectFlags(
  val qaOn: Boolean,
  val qaDisabledLanguageIds: Set<Long>,
  val usesReviews: Boolean,
) {
  fun isQaOn(languageId: Long): Boolean = qaOn && languageId !in qaDisabledLanguageIds
}
