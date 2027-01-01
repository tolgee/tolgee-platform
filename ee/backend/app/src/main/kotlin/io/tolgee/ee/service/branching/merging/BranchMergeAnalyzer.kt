package io.tolgee.ee.service.branching.merging

import io.tolgee.ee.data.branching.signature
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.model.translation.Translation
import io.tolgee.repository.KeyRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class BranchMergeAnalyzer(
  private val branchMergeKeyLoader: BranchMergeKeyLoader,
  private val keyRepository: KeyRepository,
) {
  @Transactional
  fun compute(merge: BranchMerge): List<BranchMergeChange> {
    val changes = computeChanges(merge, branchMergeKeyLoader.load(merge))
    markPreviouslyExcluded(changes, merge.changes)
    changes.forEach { it.hiddenByFilters = !merge.filters.accepts(it) }
    return changes
  }

  @Transactional
  fun reapplyFilters(merge: BranchMerge) {
    branchMergeKeyLoader.attachKeysAndSnapshots(merge.changes) { keyRepository.getWithTags(it.toSet()) }
    merge.changes.forEach { it.hiddenByFilters = !merge.filters.accepts(it) }
  }

  private fun computeChanges(
    merge: BranchMerge,
    loaded: BranchMergeKeyLoader.Loaded,
  ): List<BranchMergeChange> {
    val sourceBySnapshot = pairWithSnapshots(loaded.snapshots, loaded.sourceKeys) { merge.sourceKeyIdOf(it) }
    val targetBySnapshot = pairWithSnapshots(loaded.snapshots, loaded.targetKeys) { merge.targetKeyIdOf(it) }

    val pairedSourceIds = sourceBySnapshot.values.map { it.id }.toSet()
    val pairedTargetIds = targetBySnapshot.values.map { it.id }.toSet()
    val newSourceKeys = loaded.sourceKeys.filter { it.id !in pairedSourceIds }
    val newTargetKeys = loaded.targetKeys.filter { it.id !in pairedTargetIds }.groupBy { it.signature }

    val changesOfNewKeys =
      newSourceKeys.map { changeOfNewKey(it, newTargetKeys[it.signature]?.singleOrNull()) }
    val changesOfKnownKeys =
      loaded.snapshots.mapNotNull { snapshot ->
        val sourceKey = sourceBySnapshot[snapshot.id]
        val targetKey = targetBySnapshot[snapshot.id]
        val isSourceRecreated = sourceKey != null && sourceKey.id != merge.sourceKeyIdOf(snapshot)
        val isTargetRecreated = targetKey != null && targetKey.id != merge.targetKeyIdOf(snapshot)
        changeOfKnownKey(sourceKey, targetKey, snapshot, isSourceRecreated, isTargetRecreated)
          ?.apply { keySnapshot = snapshot }
      }
    return (changesOfNewKeys + changesOfKnownKeys).onEach { it.branchMerge = merge }
  }

  private fun pairWithSnapshots(
    snapshots: List<KeySnapshot>,
    keys: List<Key>,
    keyIdOf: (KeySnapshot) -> Long,
  ): Map<Long, Key> {
    val keysById = keys.associateBy { it.id }
    val knownIds = snapshots.map(keyIdOf).toSet()
    val keysBySignature = keys.groupBy { it.signature }
    val snapshotsBySignature = snapshots.groupBy { it.signature }

    fun recreatedKeyOf(snapshot: KeySnapshot): Key? {
      val signature = snapshot.signature
      if (snapshotsBySignature.getValue(signature).size > 1) return null
      return keysBySignature[signature]?.singleOrNull()?.takeIf { it.id !in knownIds }
    }

    return snapshots
      .mapNotNull { snapshot ->
        // Admin-import snapshots can carry negative key ids (EntityGraphDeserializer.remapKeyId), found only by name.
        val key = keysById[keyIdOf(snapshot)] ?: recreatedKeyOf(snapshot) ?: return@mapNotNull null
        snapshot.id to key
      }.toMap()
  }

  private fun changeOfNewKey(
    sourceKey: Key,
    newTargetKey: Key?,
  ): BranchMergeChange {
    if (newTargetKey != null) {
      return change(BranchKeyMergeChangeType.CONFLICT, sourceKey, newTargetKey, resolution = null)
    }
    // The target may still have a key of this name that is paired with another source key. This merge can rename
    // or delete it, so only BranchMergeExecutor.checkKeyNamesDoNotCollide can tell whether the name is free.
    return change(BranchKeyMergeChangeType.ADD, sourceKey, targetKey = null)
  }

  private fun changeOfKnownKey(
    sourceKey: Key?,
    targetKey: Key?,
    snapshot: KeySnapshot,
    isSourceRecreated: Boolean,
    isTargetRecreated: Boolean,
  ): BranchMergeChange? {
    val sourceChanged = sourceKey?.hasChanged(snapshot) ?: false
    val targetChanged = targetKey?.hasChanged(snapshot) ?: false
    return when {
      sourceKey == null && targetKey == null -> null
      sourceKey == null && targetChanged -> null
      sourceKey == null -> change(BranchKeyMergeChangeType.DELETE, sourceKey = null, targetKey)
      targetKey == null && !sourceChanged && !isSourceRecreated -> null
      targetKey == null -> change(BranchKeyMergeChangeType.ADD, sourceKey, targetKey = null)
      sourceChanged && targetChanged && targetKey.isConflicting(sourceKey, snapshot) ->
        change(BranchKeyMergeChangeType.CONFLICT, sourceKey, targetKey, resolution = null)
      sourceChanged -> change(BranchKeyMergeChangeType.UPDATE, sourceKey, targetKey)
      // Nothing to copy, but the merge has to move the baseline to the new key.
      isSourceRecreated || isTargetRecreated ->
        change(BranchKeyMergeChangeType.UPDATE, sourceKey, targetKey, BranchKeyMergeResolutionType.TARGET)
      else -> null
    }
  }

  private fun change(
    type: BranchKeyMergeChangeType,
    sourceKey: Key?,
    targetKey: Key?,
    resolution: BranchKeyMergeResolutionType? = BranchKeyMergeResolutionType.SOURCE,
  ) = BranchMergeChange().apply {
    this.change = type
    this.sourceKey = sourceKey
    this.targetKey = targetKey
    this.resolution = resolution
  }

  private fun markPreviouslyExcluded(
    changes: List<BranchMergeChange>,
    previousChanges: List<BranchMergeChange>,
  ) {
    val excluded = previousChanges.filter { it.excluded }
    val sourceIds = excluded.mapNotNull { it.sourceKey?.id }.toSet()
    val targetIds = excluded.mapNotNull { it.targetKey?.id }.toSet()
    val snapshotIds = excluded.mapNotNull { it.keySnapshot?.id }.toSet()
    changes
      .filter {
        it.sourceKey?.id in sourceIds || it.targetKey?.id in targetIds || it.keySnapshot?.id in snapshotIds
      }.forEach { it.excluded = true }
  }
}

// A disabled translation cannot be reviewed, so waiting for a review would hold its key back forever.
private val READY_TO_PROMOTE = setOf(TranslationState.REVIEWED, TranslationState.DISABLED)

private fun BranchMergeFilters.accepts(change: BranchMergeChange): Boolean {
  if (change.change == BranchKeyMergeChangeType.DELETE) return acceptsTags(change.targetKey)
  if (existingKeysOnly && change.change == BranchKeyMergeChangeType.ADD) return false
  val sourceKey = change.sourceKey ?: return true
  return acceptsTags(sourceKey) && (!reviewedOnly || isReviewed(change, sourceKey))
}

private fun isReviewed(
  change: BranchMergeChange,
  sourceKey: Key,
): Boolean {
  val isNewInTarget = change.change == BranchKeyMergeChangeType.ADD
  if (isNewInTarget && sourceKey.activeTranslations.none { it.state == TranslationState.REVIEWED }) return false
  val baseline = change.keySnapshot.takeUnless { isNewInTarget }
  return sourceKey.activeTranslations
    .filter { it.hasChangedSince(baseline) }
    .all { it.state in READY_TO_PROMOTE }
}

private fun Translation.hasChangedSince(keySnapshot: KeySnapshot?): Boolean {
  val snapshot =
    keySnapshot?.translations?.find { it.language == language.tag }
      ?: return !text.isNullOrEmpty()
  return hasChanged(snapshot)
}

private fun BranchMergeFilters.acceptsTags(key: Key?): Boolean {
  val tagNames =
    key
      ?.keyMeta
      ?.tags
      ?.map { it.name }
      .orEmpty()
  if (tag != null && tag !in tagNames) return false
  return withoutTag == null || withoutTag !in tagNames
}
