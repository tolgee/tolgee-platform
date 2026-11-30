package io.tolgee.service.project

import io.tolgee.component.LockingProvider
import io.tolgee.constants.Feature
import io.tolgee.dtos.queryResults.LanguageStatsDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Language
import io.tolgee.model.LanguageStats
import io.tolgee.model.branching.Branch
import io.tolgee.model.views.projectStats.ProjectLanguageStatsResultView
import io.tolgee.repository.LanguageStatsRepository
import io.tolgee.repository.TranslationRepository
import io.tolgee.repository.branching.BranchRepositoryOss
import io.tolgee.repository.qa.LanguageQaConfigRepository
import io.tolgee.service.language.LanguageService
import io.tolgee.service.qa.TranslationQaIssueService
import io.tolgee.service.queryBuilders.LanguageStatsProvider
import io.tolgee.util.Logging
import io.tolgee.util.debug
import io.tolgee.util.executeInNewRepeatableTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Transactional
import java.util.concurrent.ConcurrentHashMap

@Transactional
@Service
class LanguageStatsService(
  private val languageService: LanguageService,
  private val projectStatsService: ProjectStatsService,
  private val languageStatsRepository: LanguageStatsRepository,
  private val translationRepository: TranslationRepository,
  private val entityManager: EntityManager,
  private val projectService: ProjectService,
  private val lockingProvider: LockingProvider,
  private val platformTransactionManager: PlatformTransactionManager,
  private val translationQaIssueService: TranslationQaIssueService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val languageQaConfigRepository: LanguageQaConfigRepository,
  private val branchRepository: BranchRepositoryOss,
) : Logging {
  private val waitingRefreshes: MutableSet<Pair<Long, Long?>> = ConcurrentHashMap.newKeySet()

  private val skippedRefreshes: MutableSet<Pair<Long, Long?>> = ConcurrentHashMap.newKeySet()

  /**
   * Skips the refresh when another one for the same project and branch is still waiting for the lock: that one
   * opens its transaction only after this caller's changes were committed, so it already covers them. When that
   * one fails, it refreshes once more for the callers it skipped.
   */
  fun refreshLanguageStatsCoalesced(
    projectId: Long,
    branchId: Long? = null,
  ) {
    val refreshKey = projectId to branchId
    if (!waitingRefreshes.add(refreshKey)) {
      skippedRefreshes.add(refreshKey)
      return
    }
    var lockAcquired = false
    var skippedCallers = false
    try {
      refreshLanguageStatsUnderLock(projectId, branchId) {
        lockAcquired = true
        waitingRefreshes.remove(refreshKey)
        skippedCallers = skippedRefreshes.remove(refreshKey)
      }
    } catch (e: Exception) {
      if (!lockAcquired) skippedCallers = skippedRefreshes.remove(refreshKey)
      if (!skippedCallers) throw e
      refreshLanguageStats(projectId, branchId)
    } finally {
      if (!lockAcquired) {
        waitingRefreshes.remove(refreshKey)
      }
    }
  }

  fun refreshLanguageStats(
    projectId: Long,
    branchId: Long? = null,
  ) {
    refreshLanguageStatsUnderLock(projectId, branchId) {}
  }

  private fun refreshLanguageStatsUnderLock(
    projectId: Long,
    branchId: Long?,
    onLockAcquired: () -> Unit,
  ) {
    lockingProvider.withLocking("refresh-lang-stats-$projectId-${branchId ?: "default"}") {
      onLockAcquired()
      executeInNewRepeatableTransaction(platformTransactionManager) tx@{
        val languages = languageService.findAll(projectId)
        val allRawLanguageStats = getLanguageStatsRaw(projectId, branchId)
        try {
          val baseLanguage = projectService.getOrAssignBaseLanguage(projectId)
          val rawBaseLanguageStats =
            allRawLanguageStats.find { it.languageId == baseLanguage.id }
              ?: return@tx
          val projectStats = projectStatsService.getProjectStats(projectId, branchId)
          val languageStats =
            languageStatsRepository
              .getAllByProjectIdAndBranchId(
                projectId,
                branchId,
              ).associateBy { it.language.id }
              .toMutableMap()

          val project = projectService.get(projectId)
          val qaEnabled = projectFeatureGuard.isFeatureEnabled(Feature.QA_CHECKS, project)
          val qaIssueCounts =
            if (qaEnabled) {
              translationQaIssueService.getOpenIssueCountsByLanguageId(projectId, branchId)
            } else {
              emptyMap()
            }
          val qaChecksStaleCountMap =
            if (qaEnabled) {
              translationQaIssueService.getStaleCountsByLanguageId(projectId, branchId)
            } else {
              emptyMap()
            }
          val qaDisabledLanguageIds = resolveQaDisabledLanguageIds(projectId, qaEnabled)

          allRawLanguageStats
            .sortedBy { it.languageName }
            .sortedBy { it.languageId != rawBaseLanguageStats.languageId }
            .forEach { rawLanguageStats ->
              val baseWords = rawBaseLanguageStats.translatedWords + rawBaseLanguageStats.reviewedWords
              val translatedOrReviewedKeys = rawLanguageStats.translatedKeys + rawLanguageStats.reviewedKeys
              val translatedOrReviewedWords = rawLanguageStats.translatedWords + rawLanguageStats.reviewedWords
              val untranslatedWords = baseWords - translatedOrReviewedWords
              val language = languages.find { it.id == rawLanguageStats.languageId } ?: return@forEach
              val stats =
                languageStats.computeIfAbsent(language.id) {
                  LanguageStats(
                    entityManager.getReference(Language::class.java, language.id),
                    branchId?.let { entityManager.getReference(Branch::class.java, it) },
                  )
                }

              val lastUpdatedAt = translationRepository.getLastModifiedDate(language.id)

              stats.apply {
                translatedKeys = rawLanguageStats.translatedKeys
                translatedWords = rawLanguageStats.translatedWords
                translatedPercentage = rawLanguageStats.translatedWords.toDouble() / baseWords * 100
                reviewedKeys = rawLanguageStats.reviewedKeys
                reviewedWords = rawLanguageStats.reviewedWords
                hostedWords = rawLanguageStats.hostedWords
                reviewedPercentage = rawLanguageStats.reviewedWords.toDouble() / baseWords * 100
                untranslatedKeys = projectStats.keyCount - translatedOrReviewedKeys
                this.untranslatedWords = baseWords - translatedOrReviewedWords
                untranslatedPercentage = untranslatedWords.toDouble() / baseWords * 100
                translationsUpdatedAt = lastUpdatedAt
                qaIssueCount = qaIssueCounts[language.id]?.takeIf { language.id !in qaDisabledLanguageIds } ?: 0
                qaChecksStaleCount =
                  qaChecksStaleCountMap[language.id]?.takeIf { language.id !in qaDisabledLanguageIds } ?: 0
              }
            }

          languageStats.values.forEach {
            languageStatsRepository.save(it)
          }
          logger.debug {
            "Language stats refreshed for project $projectId: ${
              languageStats.values.joinToString("\n") {
                "Lang: ${it.language.tag} ${it.branch?.let {
                  "(branch: ${it.name}) "
                } ?: ""}- reviewed words: ${it.reviewedWords} translated words:${it.translatedWords}"
              }
            }"
          }
        } catch (e: NotFoundException) {
          logger.warn("Cannot save Language Stats due to NotFoundException. Project deleted too fast?", e)
        }
      }
    }
  }

  fun refreshLanguageStatsAllBranches(projectId: Long) {
    val branchIds = languageStatsRepository.getDistinctBranchIdsByProjectId(projectId)
    for (branchId in branchIds) {
      refreshLanguageStats(projectId, branchId)
    }
  }

  fun getLanguageStatsDtos(projectIds: List<Long>): Map<Long, List<LanguageStatsDto>> {
    val data =
      projectIds.associateWith { projectId ->
        languageStatsRepository.getDtosByProjectIdAndBranchId(projectId, null)
      }

    val emptyProjectsIds = projectIds.filter { data[it].isNullOrEmpty() }
    if (emptyProjectsIds.isEmpty()) {
      return data
    }

    emptyProjectsIds.forEach {
      refreshLanguageStats(it)
    }

    return projectIds.associateWith { projectId ->
      languageStatsRepository.getDtosByProjectIdAndBranchId(projectId, null)
    }
  }

  @Transactional(readOnly = true)
  fun getLanguageStats(
    projectId: Long,
    branchId: Long? = null,
  ): List<LanguageStatsDto> {
    return languageStatsRepository.getDtosByProjectIdAndBranchId(projectId, branchId)
  }

  fun getLanguageStats(
    projectId: Long,
    expectedLangs: Set<Long>,
    branchId: Long? = null,
  ): List<LanguageStatsDto> {
    val resolvedBranchId = branchId ?: branchRepository.findDefaultByProjectId(projectId)?.id
    val data = getLanguageStats(projectId, resolvedBranchId)
    val missingStats = expectedLangs.minus(data.map { it.languageId }.toSet())
    if (missingStats.isEmpty() && data.none { it.hostedWords == null }) {
      return data
    }

    refreshLanguageStats(projectId, resolvedBranchId)
    return languageStatsRepository.getDtosByProjectIdAndBranchId(projectId, resolvedBranchId)
  }

  private fun getLanguageStatsRaw(
    projectId: Long,
    branchId: Long?,
  ): List<ProjectLanguageStatsResultView> {
    return LanguageStatsProvider(entityManager, projectId, branchId).getResultForSingleProject()
  }

  private fun resolveQaDisabledLanguageIds(
    projectId: Long,
    qaEnabled: Boolean,
  ): Set<Long> {
    if (!qaEnabled) return emptySet()
    return languageQaConfigRepository.findDisabledLanguageIds(projectId)
  }
}
