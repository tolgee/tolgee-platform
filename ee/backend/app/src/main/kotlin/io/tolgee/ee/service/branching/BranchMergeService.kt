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
import io.tolgee.ee.service.branching.merging.MergeSnapshots
import io.tolgee.ee.service.branching.merging.keepsWholeTarget
import io.tolgee.ee.service.branching.merging.mergeKeySignature
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Project
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.service.branching.AbstractBranchMergeService
import io.tolgee.service.language.LanguageService
import io.tolgee.util.Logging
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
  private val branchMergeChangeRepository: BranchMergeChangeRepository,
  private val branchMergeAnalyzer: BranchMergeAnalyzer,
  private val branchMergeExecutor: BranchMergeExecutor,
  private val branchSnapshotService: BranchSnapshotService,
  private val branchMergeKeyCloneFactory: BranchMergeKeyCloneFactory,
  private val keyRepository: KeyRepository,
  @Lazy
  private val languageService: LanguageService,
  private val metrics: Metrics,
) : AbstractBranchMergeService(branchMergeChangeRepository, branchMergeRepository),
  Logging {
  @Transactional
  fun dryRun(branchMerge: BranchMerge) {
    val changes = branchMergeAnalyzer.compute(branchMerge)
    branchMerge.sourceRevision = branchMerge.sourceBranch.revision
    branchMerge.targetRevision = branchMerge.targetBranch.revision
    branchMerge.changes.clear()
    branchMerge.changes.addAll(changes)
  }

  @Transactional
  fun dryRun(
    sourceBranch: Branch,
    targetBranch: Branch,
  ): BranchMerge {
    return metrics.branchMergePreviewTimer.recordCallable {
      val branchMerge =
        BranchMerge().apply {
          this.sourceBranch = sourceBranch
          this.targetBranch = targetBranch
          this.sourceRevision = sourceBranch.revision
          this.targetRevision = targetBranch.revision
        }
      dryRun(branchMerge)
      branchMergeRepository.save(branchMerge)
      branchMerge
    }!!
  }

  @Transactional
  fun refresh(branchMerge: BranchMerge) {
    val resolvedConflicts =
      branchMerge.changes
        .filter { it.change == BranchKeyMergeChangeType.CONFLICT && it.resolution != null }
        .associateBy { ConflictKey(it.sourceKey?.id, it.targetKey?.id) }
    val excluded = branchMerge.changes.filter { it.excluded }
    val excludedSourceIds = excluded.mapNotNull { it.sourceKey?.id }.toSet()
    val excludedTargetIds = excluded.mapNotNull { it.targetKey?.id }.toSet()

    dryRun(branchMerge)

    branchMerge.changes
      .filter { it.sourceKey?.id in excludedSourceIds || it.targetKey?.id in excludedTargetIds }
      .forEach { it.excluded = true }

    branchMerge.changes
      .filter { it.change == BranchKeyMergeChangeType.CONFLICT }
      .forEach { change ->
        resolvedConflicts[ConflictKey(change.sourceKey?.id, change.targetKey?.id)]?.resolution?.let { resolution ->
          change.resolution = resolution
        }
      }
  }

  private data class ConflictKey(
    val sourceKeyId: Long?,
    val targetKeyId: Long?,
  )

  fun applyMerge(merge: BranchMerge): BranchMerge {
    return metrics.branchMergeApplyTimer.recordCallable {
      try {
        branchMergeExecutor.execute(merge)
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
    val merge =
      this.findActiveMerge(project.id, mergeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    val conflicts = branchMergeChangeRepository.findBranchMergeConflicts(project.id, mergeId, pageable)

    val languages =
      languageService.getLanguagesForTranslationsView(
        project.languages.map { it.tag }.toSet(),
        project.id,
        userId,
      )
    val allowedLanguageTags = languages.map { it.tag }.toSet()

    val keyIds = (conflicts.map { it.sourceBranchKeyId } + conflicts.map { it.targetBranchKeyId }).toSet()
    val keysById =
      if (keyIds.isEmpty()) {
        emptyMap()
      } else {
        keyRepository.findAllDetailedByIdIn(keyIds).associateBy { it.id }
      }

    conflicts.forEach { conflict ->
      conflict.sourceBranchKey = keysById[conflict.sourceBranchKeyId]!!
      conflict.targetBranchKey = keysById[conflict.targetBranchKeyId]!!
      conflict.allowedLanguageTags = allowedLanguageTags
    }
    this.enrichConflicts(conflicts, merge, allowedLanguageTags)
    return conflicts
  }

  fun getChanges(
    project: Project,
    mergeId: Long,
    type: BranchKeyMergeChangeType?,
    pageable: Pageable,
    userId: Long,
  ): Page<BranchMergeChangeView> {
    val merge =
      findActiveMerge(project.id, mergeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    val changes = branchMergeChangeRepository.findBranchMergeChanges(project.id, mergeId, type, pageable)

    getChanges(changes.toList(), merge, project, userId)

    return changes
  }

  fun getConflict(
    projectId: Long,
    mergeId: Long,
    changeId: Long,
  ): BranchMergeChange {
    return branchMergeChangeRepository.findActiveMergeConflict(projectId, mergeId, changeId)
      ?: throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
  }

  fun getChange(
    project: Project,
    mergeId: Long,
    changeId: Long,
    userId: Long,
  ): BranchMergeChangeView {
    val merge =
      findActiveMerge(project.id, mergeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    val change =
      branchMergeChangeRepository.findBranchMergeChangeById(project.id, mergeId, changeId)
        ?: throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)

    getChanges(listOf(change), merge, project, userId)

    return change
  }

  private fun getChanges(
    changes: List<BranchMergeChangeView>,
    merge: BranchMerge,
    project: Project,
    userId: Long,
  ) {
    val languages =
      languageService.getLanguagesForTranslationsView(
        project.languages.map { it.tag }.toSet(),
        project.id,
        userId,
      )
    val allowedLanguageTags = languages.map { it.tag }.toSet()

    val sourceIds = changes.mapNotNull { it.sourceBranchKeyId }
    val targetIds = changes.mapNotNull { it.targetBranchKeyId }
    val keyIds = (sourceIds + targetIds).toSet()
    val keysById =
      if (keyIds.isEmpty()) {
        emptyMap()
      } else {
        keyRepository.findAllDetailedByIdIn(keyIds).associateBy { it.id }
      }

    val snapshots = branchSnapshotService.getMergeSnapshots(merge, sourceIds, targetIds)

    changes.forEach { change ->
      change.sourceBranchKeyId?.let { id -> change.sourceBranchKey = keysById[id] }
      change.targetBranchKeyId?.let { id -> change.targetBranchKey = keysById[id] }
      change.allowedLanguageTags = allowedLanguageTags
      enrichChangeWithSnapshot(change, snapshots, allowedLanguageTags)
    }
  }

  @Transactional
  fun resolveConflict(
    projectId: Long,
    mergeId: Long,
    changeId: Long,
    resolution: BranchKeyMergeResolutionType,
  ) {
    val change = getConflict(projectId, mergeId, changeId)
    change.resolution = resolution
    metrics.branchMergeConflictCounter(resolution.name).increment()
  }

  @Transactional
  fun resolveAllConflicts(
    projectId: Long,
    mergeId: Long,
    resolution: BranchKeyMergeResolutionType,
  ) {
    findActiveMerge(projectId, mergeId) ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    branchMergeChangeRepository.resolveAllConflicts(mergeId, resolution)
  }

  @Transactional
  fun setChangesExcluded(
    projectId: Long,
    mergeId: Long,
    request: SetBranchMergeChangesExcludedRequest,
  ) {
    findActiveMerge(projectId, mergeId) ?: throw NotFoundException(Message.BRANCH_MERGE_NOT_FOUND)
    val excluded = request.excluded ?: throw BadRequestException(Message.REQUEST_VALIDATION_ERROR)
    val changeIds = request.changeIds?.distinct()
    if (changeIds == null) {
      branchMergeChangeRepository.setExcluded(mergeId, null, request.type, excluded)
      return
    }
    val updated =
      changeIds.chunked(CHANGE_IDS_CHUNK_SIZE).sumOf {
        branchMergeChangeRepository.setExcluded(mergeId, it, request.type, excluded)
      }
    // A refresh gives every change a new id, so ids of an older preview no longer match anything.
    if (updated < changeIds.size) {
      throw NotFoundException(Message.BRANCH_MERGE_CHANGE_NOT_FOUND)
    }
  }

  fun findActiveMerge(
    projectId: Long,
    mergeId: Long,
  ): BranchMerge? {
    return branchMergeRepository.findActiveMerge(projectId, mergeId)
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

  fun enrichConflicts(
    conflicts: Page<BranchMergeConflictView>,
    merge: BranchMerge,
    allowedLanguageTags: Set<String>,
  ) {
    val snapshots =
      branchSnapshotService.getMergeSnapshots(
        merge,
        conflicts.content.map { it.sourceBranchKeyId },
        conflicts.content.map { it.targetBranchKeyId },
      )
    conflicts.forEach { conflict ->
      conflict.effectiveResolutionType = conflict.resolutionType
      conflict.changedTranslations =
        computeChangedTranslations(conflict.sourceBranchKey, conflict.targetBranchKey, allowedLanguageTags)
      val resolution = conflict.resolutionType ?: return@forEach
      val snapshot = snapshots.find(conflict.sourceBranchKey, conflict.targetBranchKey)
      conflict.mergedBranchKey =
        mergeKeyView(conflict.sourceBranchKey, conflict.targetBranchKey, snapshot, resolution)
    }
  }

  private fun enrichChangeWithSnapshot(
    change: BranchMergeChangeView,
    snapshots: MergeSnapshots,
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
        val snapshot = snapshots.find(sourceKey, targetKey)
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
