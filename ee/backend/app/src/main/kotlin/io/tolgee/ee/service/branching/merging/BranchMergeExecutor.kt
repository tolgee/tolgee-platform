package io.tolgee.ee.service.branching.merging

import io.tolgee.component.CurrentDateProvider
import io.tolgee.constants.Message
import io.tolgee.ee.data.branching.AppliedChange
import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.ee.data.branching.signature
import io.tolgee.ee.exceptions.BranchMergeConflictNotResolvedException
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.service.branching.BranchSnapshotService
import io.tolgee.ee.service.branching.LiveKeySignatures
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.branching.Branch
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.key.Key
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import io.tolgee.service.key.KeyMetaService
import io.tolgee.service.key.KeyService
import io.tolgee.service.key.NamespaceService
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
  private val namespaceService: NamespaceService,
  private val translationService: TranslationService,
  private val currentDateProvider: CurrentDateProvider,
  private val branchSnapshotService: BranchSnapshotService,
  private val branchRepository: BranchRepository,
  private val liveKeySignatures: LiveKeySignatures,
  private val entityManager: EntityManager,
) {
  @Transactional
  fun execute(
    merge: BranchMerge,
    keepsSourceBranch: Boolean,
  ): BranchMerge {
    val included = merge.includedChanges
    attachKeysAndSnapshots(included)
    val renames = included.mapNotNull { renameOf(it) }
    checkKeyNamesDoNotCollide(merge.targetBranch, included, renames)
    val applied = applyChanges(merge.targetBranch, included, renames)
    // Clears the changes, which have to go before the snapshots they point to.
    merge.markMerged(currentDateProvider.date)
    entityManager.flush()
    if (keepsSourceBranch) {
      branchSnapshotService.advanceSnapshot(merge, applied)
      invalidateOtherOpenMerges(merge)
    }
    return merge
  }

  private fun applyChanges(
    targetBranch: Branch,
    changes: List<BranchMergeChange>,
    renames: List<Rename>,
  ): List<AppliedChange> {
    val (deletions, rest) = changes.partition { it.change == BranchKeyMergeChangeType.DELETE }
    val (additions, edits) = rest.partition { it.targetKey == null }
    val deleted = deletions.mapNotNull { appliedDeletionOf(it) }
    keyService.softDeleteMultiple(deleted.map { it.targetKey.id })
    // The unique index on active key names is checked per statement, and Hibernate orders the statements of one
    // flush its own way. Names freed by deletions and renames have to be in the database before they are reused.
    entityManager.flush()
    val edited = edits.mapNotNull { applyEdit(it) }
    applyRenames(renames)
    return deleted + edited + additions.mapNotNull { applyAddition(it, targetBranch) }
  }

  private fun invalidateOtherOpenMerges(merge: BranchMerge) {
    branchRepository.incrementRevisions(listOf(merge.childBranch.id))
  }

  private fun checkKeyNamesDoNotCollide(
    targetBranch: Branch,
    changes: List<BranchMergeChange>,
    renames: List<Rename>,
  ) {
    val added = changes.filter { it.targetKey == null }.mapNotNull { it.sourceKey?.signature }
    val wanted = added + renames.map { it.to }
    if (wanted.isEmpty()) return
    val deleted = changes.filter { it.change == BranchKeyMergeChangeType.DELETE }.mapNotNull { it.targetKey?.signature }
    val freed = deleted + renames.map { it.key.signature }
    val kept = liveKeySignatures.find(targetBranch, wanted.map { it.name }) - freed.toSet()
    val wantedTwice = wanted.groupBy { it }.filterValues { it.size > 1 }.keys
    val colliding = wanted.filter { it in kept } + wantedTwice
    if (colliding.isNotEmpty()) {
      throw BadRequestException(Message.BRANCH_MERGE_KEY_NAME_COLLISION, colliding.map { it.name }.distinct())
    }
  }

  private class Rename(
    val key: Key,
    val to: KeySignature,
  )

  private fun renameOf(change: BranchMergeChange): Rename? {
    val sourceKey = change.sourceKey ?: return null
    val targetKey = change.targetKey ?: return null
    val resolution = change.resolution ?: return null
    if (keepsWholeTarget(change.keySnapshot, resolution)) return null
    val to = mergeKeySignature(sourceKey, targetKey, change.keySnapshot, resolution)
    if (to == targetKey.signature) return null
    return Rename(targetKey, to)
  }

  /**
   * The unique index checks every updated row on its own, so a name held by another renamed key has to be freed
   * first. Such a key waits under a temporary name.
   */
  private fun applyRenames(renames: List<Rename>) {
    if (renames.isEmpty()) return
    val oldNamespaces = renames.map { it.key.namespace }.distinct()
    val newNamespaces =
      renames
        .mapNotNull { rename -> rename.to.namespace?.let { it to rename.key.project.id } }
        .distinct()
        .associate { (name, projectId) -> name to namespaceService.findOrCreate(name, projectId) }
    val wanted = renames.map { it.to }.toSet()
    val blockingIds = renames.map { it.key }.filter { it.signature in wanted }.map { it.id }
    entityManager.flush()
    blockingIds.chunked(IDS_CHUNK_SIZE).forEach { keyRepository.setTemporaryNames(it, "${UUID.randomUUID()}-") }
    renames.forEach {
      it.key.name = it.to.name
      it.key.namespace = newNamespaces[it.to.namespace]
    }
    entityManager.flush()
    namespaceService.deleteUnusedNamespaces(oldNamespaces)
  }

  private fun attachKeysAndSnapshots(changes: List<BranchMergeChange>) {
    val keyIds = changes.flatMap { listOfNotNull(it.sourceKey?.id, it.targetKey?.id) }.toSet()
    if (keyIds.isEmpty()) {
      return
    }
    val keysById = keyRepository.findAllDetailedByIdIn(keyIds).associateBy { it.id }
    if (keysById.isNotEmpty()) {
      keyRepository.findAllWithScreenshotsByIdIn(keysById.keys)
    }
    val snapshotsById = branchSnapshotService.getSnapshots(changes.mapNotNull { it.keySnapshot?.id })

    changes.forEach { change ->
      change.sourceKey = keysById[change.sourceKey?.id]
      change.targetKey = keysById[change.targetKey?.id]
      change.keySnapshot = snapshotsById[change.keySnapshot?.id]
    }
  }

  private fun applyEdit(change: BranchMergeChange): AppliedChange? {
    val sourceKey = change.sourceKey ?: return null
    val targetKey = change.targetKey ?: return null
    val resolution = change.resolution ?: throw BranchMergeConflictNotResolvedException()
    if (!keepsWholeTarget(change.keySnapshot, resolution)) {
      targetKey.merge(sourceKey, change.keySnapshot, resolution)
      persistAfterMerge(targetKey)
    }
    return AppliedChange(sourceKey, targetKey, change.keySnapshot)
  }

  private fun applyAddition(
    change: BranchMergeChange,
    targetBranch: Branch,
  ): AppliedChange? {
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

    sourceKey.activeTranslations.forEach { sourceTranslation ->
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
    return AppliedChange(sourceKey, newKey, change.keySnapshot)
  }

  private fun appliedDeletionOf(change: BranchMergeChange): AppliedChange? {
    val targetKey = change.targetKey ?: return null
    return AppliedChange(sourceKey = null, targetKey, change.keySnapshot)
  }

  private fun persistAfterMerge(key: Key) {
    key.translations.forEach {
      if (it.id == 0L) {
        translationService.save(it)
      }
    }
  }

  companion object {
    private const val IDS_CHUNK_SIZE = 10_000
  }
}
