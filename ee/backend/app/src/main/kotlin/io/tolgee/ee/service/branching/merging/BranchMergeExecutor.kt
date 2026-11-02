package io.tolgee.ee.service.branching.merging

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.ee.data.branching.AppliedChange
import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.ee.data.branching.signature
import io.tolgee.ee.exceptions.BranchMergeConflictNotResolvedException
import io.tolgee.ee.service.branching.BranchSnapshotService
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.service.key.KeyMetaService
import io.tolgee.service.key.KeyService
import io.tolgee.service.translation.TranslationService
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.LinkedHashMap
import java.util.UUID

@Service
class BranchMergeExecutor(
  private val keyRepository: KeyRepository,
  private val keyMetaService: KeyMetaService,
  private val keyService: KeyService,
  private val translationService: TranslationService,
  private val currentDateProvider: CurrentDateProvider,
  private val branchSnapshotService: BranchSnapshotService,
  private val entityManager: EntityManager,
) {
  @Transactional
  fun execute(merge: BranchMerge): BranchMerge {
    attachKeysForMerge(merge)
    val snapshots = branchSnapshotService.getMergeSnapshots(merge)
    val renames = merge.changes.mapNotNull { renameOf(it, snapshots) }
    checkKeyNamesDoNotCollide(merge, renames)
    val applied = applyChanges(merge, renames, snapshots)
    entityManager.flush()
    branchSnapshotService.advanceSnapshot(merge, applied)
    return finalizeMerge(merge)
  }

  private fun applyChanges(
    merge: BranchMerge,
    renames: List<Rename>,
    snapshots: MergeSnapshots,
  ): List<AppliedChange> {
    val apply = { change: BranchMergeChange ->
      val snapshot = snapshots.findOfRecreatedKeys(change.sourceKey, change.targetKey)
      applyChange(change, merge, snapshots)?.copy(snapshot = snapshot)
    }
    val (deletions, rest) = merge.changes.partition { it.change == BranchKeyMergeChangeType.DELETE }
    val (additions, edits) = rest.partition { it.change == BranchKeyMergeChangeType.ADD }
    val deleted = deletions.mapNotNull { apply(it) }
    keyService.softDeleteMultiple(deleted.map { it.targetKey.id })
    val edited = edits.mapNotNull { apply(it) }
    applyRenames(renames, merge.targetBranch)
    // Hibernate flushes inserts before updates; without this an added key reusing a name that a rename
    // just freed violates the active-key unique index.
    entityManager.flush()
    return deleted + edited + additions.mapNotNull { apply(it) }
  }

  private fun applyChange(
    change: BranchMergeChange,
    merge: BranchMerge,
    snapshots: MergeSnapshots,
  ): AppliedChange? {
    if (change.excluded) return null
    return when (change.change) {
      BranchKeyMergeChangeType.ADD -> applyAddition(change, merge.targetBranch)
      BranchKeyMergeChangeType.UPDATE -> applyUpdate(change, snapshots.find(change.sourceKey, change.targetKey))
      BranchKeyMergeChangeType.DELETE -> applyDeletion(change)
      BranchKeyMergeChangeType.CONFLICT -> applyConflict(change, snapshots.find(change.sourceKey, change.targetKey))
    }
  }

  private fun checkKeyNamesDoNotCollide(
    merge: BranchMerge,
    renames: List<Rename>,
  ) {
    val fromSource = merge.changes.filter { !it.excluded && it.resolution == BranchKeyMergeResolutionType.SOURCE }
    val added = fromSource.filter { it.targetKey == null }.mapNotNull { it.sourceKey?.signature }
    val deleted =
      fromSource
        .filter { it.change == BranchKeyMergeChangeType.DELETE }
        .mapNotNull { it.targetKey?.signature }
    val wanted = added + renames.map { it.to }
    if (wanted.isEmpty()) return
    val freed = deleted + renames.map { it.key.signature }
    val kept = getLiveSignatures(merge.targetBranch, wanted) - freed.toSet()
    if (wanted.any { it in kept } || wanted.toSet().size < wanted.size) {
      throw BadRequestException(Message.BRANCH_MERGE_KEY_NAME_COLLISION)
    }
  }

  private fun getLiveSignatures(
    branch: Branch,
    signatures: List<KeySignature>,
  ): Set<KeySignature> =
    signatures
      .map { it.name }
      .chunked(KEY_NAME_LOOKUP_CHUNK_SIZE)
      .flatMap { keyRepository.findActiveByProjectIdAndNames(branch.project.id, it) }
      .filter { it.branch?.id == branch.id || (it.branch == null && branch.isDefault) }
      .map { it.signature }
      .toSet()

  private class Rename(
    val key: Key,
    val to: KeySignature,
  )

  private fun renameOf(
    change: BranchMergeChange,
    snapshots: MergeSnapshots,
  ): Rename? {
    if (change.excluded) return null
    val sourceKey = change.sourceKey ?: return null
    val targetKey = change.targetKey ?: return null
    val resolution = change.resolution ?: BranchKeyMergeResolutionType.SOURCE
    val snapshotKey = snapshots.find(change.sourceKey, change.targetKey)
    if (keepsWholeTarget(snapshotKey, resolution)) return null
    val to = mergeKeySignature(sourceKey, targetKey, snapshotKey, resolution)
    if (to == targetKey.signature) return null
    return Rename(targetKey, to)
  }

  /**
   * The name check sees every rename on its own, so a rename waits until the key holding its new name is renamed.
   * Keys that wait for each other in a circle are released by parking one of them under a temporary name.
   */
  private fun applyRenames(
    renames: List<Rename>,
    targetBranch: Branch,
  ) {
    val branchName = targetBranch.name.takeUnless { targetBranch.isDefault }
    var waiting = renames
    while (waiting.isNotEmpty()) {
      val held = waiting.map { it.key.signature }.toSet()
      val (blocked, free) = waiting.partition { it.to in held }
      if (free.isEmpty()) {
        val parked = blocked.first().key
        keyService.edit(parked, UUID.randomUUID().toString(), parked.namespace?.name, branchName)
      }
      free.forEach { keyService.edit(it.key, it.to.name, it.to.namespace, branchName) }
      waiting = blocked
    }
  }

  private fun finalizeMerge(merge: BranchMerge): BranchMerge {
    merge.markMerged(currentDateProvider.date)
    return merge
  }

  private fun attachKeysForMerge(merge: BranchMerge) {
    val sourceIds = merge.changes.mapNotNull { it.sourceKey?.id }.toSet()
    val targetIds = merge.changes.mapNotNull { it.targetKey?.id }.toSet()
    if (sourceIds.isEmpty() && targetIds.isEmpty()) {
      return
    }

    val detailedKeysById =
      keyRepository.findAllDetailedByIdIn(sourceIds + targetIds).associateBy { it.id }
    if (detailedKeysById.isNotEmpty()) {
      keyRepository.findAllWithScreenshotsByIdIn(detailedKeysById.keys)
    }

    merge.changes.forEach { change ->
      change.sourceKey?.id?.let { id -> change.sourceKey = detailedKeysById[id] }
      change.targetKey?.id?.let { id -> change.targetKey = detailedKeysById[id] }
    }
  }

  private fun applyConflict(
    change: BranchMergeChange,
    keySnapshot: KeySnapshot?,
  ): AppliedChange? {
    change.resolution ?: throw BranchMergeConflictNotResolvedException()
    return applyUpdate(change, keySnapshot)
  }

  private fun applyUpdate(
    change: BranchMergeChange,
    snapshotKey: KeySnapshot?,
  ): AppliedChange? {
    val resolution = change.resolution ?: BranchKeyMergeResolutionType.SOURCE
    val sourceKey = change.sourceKey ?: return null
    val targetKey =
      change.targetKey ?: return applyAddition(change, change.branchMerge.targetBranch)
    if (keepsWholeTarget(snapshotKey, resolution)) {
      return AppliedChange(sourceKey, targetKey)
    }
    targetKey.merge(sourceKey, snapshotKey, resolution)
    persistAfterMerge(targetKey)
    return AppliedChange(sourceKey, targetKey)
  }

  private fun applyAddition(
    change: BranchMergeChange,
    targetBranch: Branch,
  ): AppliedChange? {
    if (change.resolution != BranchKeyMergeResolutionType.SOURCE) {
      return null
    }
    val sourceKey = change.sourceKey ?: return null

    val newKey =
      Key().apply {
        name = sourceKey.name
        namespace = sourceKey.namespace
        isPlural = sourceKey.isPlural
        pluralArgName = sourceKey.pluralArgName
        maxCharLimit = sourceKey.maxCharLimit
        project = targetBranch.project
        branch = targetBranch
      }
    keyRepository.save(newKey)

    sourceKey.keyMeta?.let { sourceMeta ->
      val newMeta = keyMetaService.getOrCreateForKey(newKey)
      newMeta.description = sourceMeta.description
      newMeta.custom = sourceMeta.custom?.let { LinkedHashMap(it) }
      newMeta.usageContext = sourceMeta.usageContext
      newMeta.tags.clear()
      newMeta.tags.addAll(sourceMeta.tags)
    }

    sourceKey.translations.forEach { sourceTranslation ->
      val translation =
        Translation(
          text = sourceTranslation.text,
        ).apply {
          key = newKey
          language = sourceTranslation.language
          state = sourceTranslation.state
          auto = sourceTranslation.auto
          mtProvider = sourceTranslation.mtProvider
          outdated = sourceTranslation.outdated
        }
      sourceTranslation.labels.forEach(translation::addLabel)
      translationService.save(translation)
    }

    sourceKey.keyScreenshotReferences.forEach { reference ->
      val newReference =
        KeyScreenshotReference().apply {
          key = newKey
          screenshot = reference.screenshot
          positions = reference.positions?.toMutableList()
          originalText = reference.originalText
        }
      newKey.keyScreenshotReferences.add(newReference)
    }
    return AppliedChange(sourceKey, newKey)
  }

  private fun applyDeletion(change: BranchMergeChange): AppliedChange? {
    if (change.resolution != BranchKeyMergeResolutionType.SOURCE) {
      return null
    }
    val targetKey = change.targetKey ?: return null
    change.targetKey = null
    return AppliedChange(null, targetKey)
  }

  private fun persistAfterMerge(key: Key) {
    key.translations.forEach {
      if (it.id == 0L) {
        translationService.save(it)
      }
    }
  }

  companion object {
    private const val KEY_NAME_LOOKUP_CHUNK_SIZE = 10_000
  }
}
