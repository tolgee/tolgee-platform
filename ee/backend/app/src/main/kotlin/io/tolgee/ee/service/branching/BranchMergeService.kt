package io.tolgee.ee.service.branching

import io.tolgee.Metrics
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.branching.BranchMergeChangeView
import io.tolgee.dtos.queryResults.branching.BranchMergeConflictView
import io.tolgee.dtos.queryResults.branching.BranchMergeView
import io.tolgee.dtos.request.branching.SetBranchMergeChangesExcludedRequest
import io.tolgee.ee.exceptions.BranchMergeConflictNotResolvedException
import io.tolgee.ee.repository.branching.BranchMergeChangeRepository
import io.tolgee.ee.repository.branching.BranchMergeRepository
import io.tolgee.ee.service.branching.merging.BranchMergeAnalyzer
import io.tolgee.ee.service.branching.merging.BranchMergeExecutor
import io.tolgee.ee.service.branching.merging.keepsWholeTarget
import io.tolgee.ee.service.branching.merging.mergeKeySignature
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Project
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.service.branching.AbstractBranchMergeService
import io.tolgee.service.language.LanguageService
import io.tolgee.util.Logging
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.context.annotation.Lazy
import org.springframework.context.annotation.Primary
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Primary
@Service
class BranchMergeService(
  private val branchMergeRepository: BranchMergeRepository,
  private val branchSyncState: BranchSyncState,
  private val branchMergeChangeRepository: BranchMergeChangeRepository,
  private val branchMergeAnalyzer: BranchMergeAnalyzer,
  private val branchMergeExecutor: BranchMergeExecutor,
  private val branchSnapshotService: BranchSnapshotService,
  private val branchMergeKeyCloneFactory: BranchMergeKeyCloneFactory,
  private val keyRepository: KeyRepository,
  @Lazy
  private val languageService: LanguageService,
  private val metrics: Metrics,
  private val entityManager: EntityManager,
) : AbstractBranchMergeService(branchMergeChangeRepository, branchMergeRepository),
  Logging {
  @Transactional
  fun dryRun(
    sourceBranch: Branch,
    targetBranch: Branch,
    filters: BranchMergeFilters = BranchMergeFilters(),
  ): BranchMerge {
    return metrics.branchMergePreviewTimer.recordCallable {
      val branchMerge =
        BranchMerge().apply {
          this.sourceBranch = sourceBranch
          this.targetBranch = targetBranch
          this.sourceRevision = sourceBranch.revision
          this.targetRevision = targetBranch.revision
          this.filters = filters
        }
      recomputeChanges(branchMerge)
      markInSyncWhenEmpty(branchMerge)
      branchMergeRepository.save(branchMerge)
      branchMerge
    }!!
  }

  @Transactional
  fun refresh(
    branchMerge: BranchMerge,
    filters: BranchMergeFilters? = null,
  ) {
    if (filters != null && branchMerge.isRevisionValid) {
      branchMerge.filters = filters
      branchMergeAnalyzer.reapplyFilters(branchMerge)
      branchMerge.markPreviewChanged()
      return
    }
    val previousResolutions =
      branchMerge.changes
        .filter { it.resolution != null }
        .associate { it.identity to it.resolution }

    filters?.let { branchMerge.filters = it }
    recomputeChanges(branchMerge)
    markInSyncWhenEmpty(branchMerge)

    branchMerge.changes.forEach { change ->
      previousResolutions[change.identity]?.let { change.resolution = it }
    }
  }

  private fun recomputeChanges(branchMerge: BranchMerge) {
    val changes = branchMergeAnalyzer.compute(branchMerge)
    branchMerge.sourceRevision = branchMerge.sourceBranch.revision
    branchMerge.targetRevision = branchMerge.targetBranch.revision
    branchMerge.changes.clear()
    branchMerge.changes.addAll(changes)
    branchMerge.markPreviewChanged()
  }

  private fun markInSyncWhenEmpty(branchMerge: BranchMerge) {
    if (branchMerge.changes.isEmpty()) branchSyncState.markNothingToApply(branchMerge)
  }

  private val BranchMergeChange.identity get() = Triple(change, sourceKey?.id, targetKey?.id)

  fun applyMerge(
    merge: BranchMerge,
    keepsSourceBranch: Boolean,
  ): BranchMerge {
    return metrics.branchMergeApplyTimer.recordCallable {
      try {
        branchMergeExecutor.execute(merge, keepsSourceBranch)
      } catch (_: BranchMergeConflictNotResolvedException) {
        throw BadRequestException(Message.BRANCH_MERGE_CONFLICTS_NOT_RESOLVED)
      }
    }!!
  }

  fun getMerges(
    projectId: Long,
    pageable: Pageable,
  ): Page<BranchMergeView> {
    return branchMergeRepository.findBranchMerges(projectId, pageable)
  }

  fun getMergeView(
    projectId: Long,
    mergeId: Long,
  ): BranchMergeView {
    return branchMergeRepository.findBranchMergeView(projectId, mergeId)
      ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
  }

  fun getConflicts(
    project: Project,
    mergeId: Long,
    pageable: Pageable,
    userId: Long,
  ): Page<BranchMergeConflictView> {
    getActiveMerge(project.id, mergeId)
    val conflicts = branchMergeChangeRepository.findBranchMergeConflicts(project.id, mergeId, pageable)

    val allowedLanguageTags = allowedLanguageTags(project, userId)

    val keyIds = (conflicts.map { it.sourceBranchKeyId } + conflicts.map { it.targetBranchKeyId }).toSet()
    val keysById = findKeysById(keyIds)

    conflicts.forEach { conflict ->
      conflict.sourceBranchKey = keysById[conflict.sourceBranchKeyId]!!
      conflict.targetBranchKey = keysById[conflict.targetBranchKeyId]!!
      conflict.allowedLanguageTags = allowedLanguageTags
    }
    this.enrichConflicts(conflicts, allowedLanguageTags)
    return conflicts
  }

  fun getChanges(
    project: Project,
    mergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
    userId: Long,
  ): Page<BranchMergeChangeView> {
    getActiveMerge(project.id, mergeId)
    val changes = branchMergeChangeRepository.findBranchMergeChanges(project.id, mergeId, type, pageable)

    enrichChanges(changes.toList(), project, userId)

    return changes
  }

  fun getChange(
    project: Project,
    mergeId: Long,
    changeId: Long,
    userId: Long,
  ): BranchMergeChangeView {
    getActiveMerge(project.id, mergeId)
    val change =
      branchMergeChangeRepository.findBranchMergeChangeById(project.id, mergeId, changeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)

    enrichChanges(listOf(change), project, userId)

    return change
  }

  private fun enrichChanges(
    changes: List<BranchMergeChangeView>,
    project: Project,
    userId: Long,
  ) {
    val allowedLanguageTags = allowedLanguageTags(project, userId)

    val sourceIds = changes.mapNotNull { it.sourceBranchKeyId }
    val targetIds = changes.mapNotNull { it.targetBranchKeyId }
    val keyIds = (sourceIds + targetIds).toSet()
    val keysById = findKeysById(keyIds)

    val snapshots = branchSnapshotService.getSnapshots(changes.mapNotNull { it.keySnapshotId })

    changes.forEach { change ->
      change.sourceBranchKeyId?.let { id -> change.sourceBranchKey = keysById[id] }
      change.targetBranchKeyId?.let { id -> change.targetBranchKey = keysById[id] }
      change.allowedLanguageTags = allowedLanguageTags
      enrichChangeWithSnapshot(change, snapshots[change.keySnapshotId], allowedLanguageTags)
    }
  }

  @Transactional
  fun resolveConflict(
    projectId: Long,
    mergeId: Long,
    changeId: Long,
    resolution: BranchKeyMergeResolutionType,
  ) {
    branchMergeRepository.lock(projectId, mergeId)
    val change = getOfferedChange(projectId, mergeId, changeId)
    change.branchMerge.markPreviewChanged()
    metrics.branchMergeConflictCounter(resolution.name).increment()
    if (change.isAdditionOrDeletion) {
      change.excluded = resolution == BranchKeyMergeResolutionType.TARGET
      return
    }
    change.resolution = resolution
  }

  private fun getOfferedChange(
    projectId: Long,
    mergeId: Long,
    changeId: Long,
  ): BranchMergeChange {
    return branchMergeChangeRepository.findOfferedActiveMergeChange(projectId, mergeId, changeId)
      ?: throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
  }

  @Transactional
  fun resolveAllConflicts(
    projectId: Long,
    mergeId: Long,
    resolution: BranchKeyMergeResolutionType,
  ) {
    branchMergeRepository.lock(projectId, mergeId)
    getActiveMerge(projectId, mergeId).markPreviewChanged()
    branchMergeChangeRepository.resolveAllConflicts(mergeId, resolution)
  }

  @Transactional
  fun setChangesExcluded(
    projectId: Long,
    mergeId: Long,
    request: SetBranchMergeChangesExcludedRequest,
  ) {
    if (request.changeIds?.isEmpty() == true) return
    val excluded = request.excluded ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR)
    branchMergeRepository.lock(projectId, mergeId)
    getActiveMerge(projectId, mergeId).markPreviewChanged()
    val changeIds = request.changeIds?.distinct()
    if (changeIds == null) {
      branchMergeChangeRepository.setExcluded(mergeId, null, request.type, excluded)
      return
    }
    val updated =
      changeIds.chunked(CHANGE_IDS_CHUNK_SIZE).sumOf {
        branchMergeChangeRepository.setExcluded(mergeId, it, request.type, excluded)
      }
    if (updated < changeIds.size) {
      throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
    }
  }

  private fun getActiveMerge(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge = findActiveMerge(projectId, mergeId) ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)

  fun findActiveMerge(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge? {
    return branchMergeRepository.findActiveMerge(projectId, mergeId)
  }

  fun getActiveMergeForUpdate(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge {
    branchMergeRepository.lock(projectId, mergeId)
    val merge =
      findActiveMergeFull(projectId, mergeId) ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    // The request may have loaded the branches before it got the lock, and their revisions decide if the merge is valid.
    entityManager.refresh(merge.sourceBranch)
    entityManager.refresh(merge.targetBranch)
    return merge
  }

  fun markOpenMergesIntoOutdated(branch: Branch) {
    branchMergeRepository.markOpenMergesIntoOutdated(branch.id)
  }

  fun lockBranches(merge: BranchMerge) {
    // In id order, so two applies between the same branches cannot deadlock.
    listOf(merge.sourceBranch, merge.targetBranch)
      .sortedBy { it.id }
      .forEach { entityManager.refresh(it, LockModeType.PESSIMISTIC_WRITE) }
  }

  fun findActiveMergeFull(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge? {
    return branchMergeRepository.findActiveMergeFull(projectId, mergeId)
  }

  fun deleteMerge(
    projectId: Long,
    mergeId: Long,
  ) {
    val merge =
      branchMergeRepository.findMerge(projectId, mergeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    branchMergeRepository.delete(merge)
  }

  private fun allowedLanguageTags(
    project: Project,
    userId: Long,
  ): Set<String> =
    languageService
      .getLanguagesForTranslationsView(project.languages.map { it.tag }.toSet(), project.id, userId)
      .map { it.tag }
      .toSet()

  private fun findKeysById(ids: Set<Long>): Map<Long, Key> {
    if (ids.isEmpty()) return emptyMap()
    return keyRepository.findAllDetailedByIdIn(ids).associateBy { it.id }
  }

  private fun enrichConflicts(
    conflicts: Page<BranchMergeConflictView>,
    allowedLanguageTags: Set<String>,
  ) {
    val snapshots = branchSnapshotService.getSnapshots(conflicts.content.mapNotNull { it.keySnapshotId })
    conflicts.forEach { conflict ->
      conflict.effectiveResolutionType = conflict.resolutionType
      conflict.changedTranslations =
        computeChangedTranslations(conflict.sourceBranchKey, conflict.targetBranchKey, allowedLanguageTags)
      val resolution = conflict.resolutionType ?: return@forEach
      conflict.mergedBranchKey =
        mergeKeyView(
          conflict.sourceBranchKey,
          conflict.targetBranchKey,
          snapshots[conflict.keySnapshotId],
          resolution,
        )
    }
  }

  private fun enrichChangeWithSnapshot(
    change: BranchMergeChangeView,
    snapshot: KeySnapshot?,
    allowedLanguageTags: Set<String>,
  ) {
    change.effectiveResolutionType = change.resolutionType
    if (change.changeType == BranchKeyMergeChangeType.UPDATE ||
      change.changeType == BranchKeyMergeChangeType.CONFLICT
    ) {
      val sourceKey = change.sourceBranchKey
      val targetKey = change.targetBranchKey
      change.changedTranslations = computeChangedTranslations(sourceKey, targetKey, allowedLanguageTags)
      val resolution =
        when (change.changeType) {
          BranchKeyMergeChangeType.CONFLICT -> change.resolutionType
          else -> change.resolutionType ?: BranchKeyMergeResolutionType.SOURCE
        }
      if (sourceKey != null && targetKey != null && resolution != null) {
        change.mergedBranchKey = mergeKeyView(sourceKey, targetKey, snapshot, resolution)
      }
    }
  }

  private fun mergeKeyView(
    source: Key,
    target: Key,
    snapshot: KeySnapshot?,
    resolution: BranchKeyMergeResolutionType,
  ): Key {
    val merged = branchMergeKeyCloneFactory.cloneForMerge(target)
    if (keepsWholeTarget(snapshot, resolution)) return merged
    merged.merge(source, snapshot, resolution)
    val signature = mergeKeySignature(source, target, snapshot, resolution)
    merged.name = signature.name
    merged.namespace = listOf(source, target).map { it.namespace }.find { it?.name == signature.namespace }
    return merged
  }

  private fun computeChangedTranslations(
    source: Key?,
    target: Key?,
    allowedLanguageTags: Set<String>,
  ): List<String>? {
    if (source == null || target == null) {
      return null
    }
    val sourceByLang = source.translations.associateBy { it.language.tag }
    val targetByLang = target.translations.associateBy { it.language.tag }
    val languages = (sourceByLang.keys + targetByLang.keys).filter { it in allowedLanguageTags }
    return languages
      .filter { language ->
        Translation.differ(sourceByLang[language], targetByLang[language])
      }.sorted()
  }

  companion object {
    private const val CHANGE_IDS_CHUNK_SIZE = 10_000
  }
}
