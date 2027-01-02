package io.tolgee.ee.service.aiReview

import io.tolgee.constants.Feature
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.exceptions.LlmProviderNotFoundException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.aiReview.TranslationAiReview
import io.tolgee.model.translation.Translation
import io.tolgee.repository.aiReview.TranslationAiReviewRepository
import io.tolgee.repository.aiReview.TranslationAiReviewRepository.BranchSiblingScoreView
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Component

@Component
class AiReviewScoreReuse(
  private val aiReviewPromptService: AiReviewPromptService,
  private val llmProviderService: LlmProviderService,
  private val reviewRepository: TranslationAiReviewRepository,
  private val projectService: ProjectService,
  private val projectFeatureGuard: ProjectFeatureGuard,
) {
  data class ReviewSetup(
    val promptId: Long?,
    val promptRevision: Int?,
    val providers: Set<Pair<String, String?>>,
  )

  fun findReusableRow(
    row: TranslationAiReview,
    translation: Translation,
    promptId: Long?,
    baseLanguageId: Long?,
  ): TranslationAiReview? {
    val project = projectService.getDto(translation.key.project.id)
    if (row.score == null && !isBranchingEnabled(project)) return null
    val setup = currentSetup(project.organizationOwnerId, project.id, promptId) ?: return null
    if (isOwnScoreValid(row, translation, setup)) return row
    val candidates = branchSiblingScores(project, listOf(translation.id), baseLanguageId)[translation.id].orEmpty()
    return bestBranchSibling(candidates, setup)
  }

  fun currentSetup(
    organizationId: Long,
    projectId: Long,
    promptId: Long?,
  ): ReviewSetup? {
    try {
      val prompt = aiReviewPromptService.resolve(projectId, promptId)
      val providers =
        llmProviderService.getCandidateProviders(
          organizationId,
          prompt.dto.providerName,
          AiReviewPromptService.JOB_PRIORITY,
        )
      return ReviewSetup(prompt.saved?.id, prompt.saved?.revision, providers.map { it.name to it.model }.toSet())
    } catch (e: NotFoundException) {
      return null
    } catch (e: LlmProviderNotFoundException) {
      return null
    }
  }

  // An AI-managed row survives a change of the source text, so its score can be from the old one.
  fun isOwnScoreValid(
    row: TranslationAiReview,
    translation: Translation,
    setup: ReviewSetup,
  ): Boolean = !AiReviewEligibility.isAiManagedReview(translation, row) && isValid(row, translation, setup)

  private fun isValid(
    row: TranslationAiReview,
    translation: Translation,
    setup: ReviewSetup,
  ): Boolean {
    if (row.status !in AiReviewEligibility.RESULT_STATUSES) return false
    if (row.score == null) return false
    if (translation.outdated) return false
    if (!AiReviewEligibility.isReviewForCurrentText(translation, row)) return false
    if (row.promptId != setup.promptId || row.promptRevision != setup.promptRevision) return false
    val providerName = row.providerName ?: return false
    return (providerName to row.model) in setup.providers
  }

  fun branchSiblingScores(
    projectId: Long,
    translationIds: Collection<Long>,
    baseLanguageId: Long?,
  ): Map<Long, List<BranchSiblingScoreView>> =
    branchSiblingScores(projectService.getDto(projectId), translationIds, baseLanguageId)

  private fun branchSiblingScores(
    project: ProjectDto,
    translationIds: Collection<Long>,
    baseLanguageId: Long?,
  ): Map<Long, List<BranchSiblingScoreView>> {
    if (baseLanguageId == null || !isBranchingEnabled(project)) return emptyMap()
    return reviewRepository.findBranchSiblingScores(translationIds, baseLanguageId).groupBy { it.translationId }
  }

  fun bestBranchSibling(
    candidates: List<BranchSiblingScoreView>,
    setup: ReviewSetup,
  ): TranslationAiReview? =
    candidates
      .filter { isValid(it.review, it.scoredTranslation, setup) }
      .map { it.review }
      .minByOrNull { it.score ?: Int.MAX_VALUE }

  private fun isBranchingEnabled(project: ProjectDto): Boolean =
    projectFeatureGuard.isFeatureEnabled(Feature.BRANCHING, project)
}
