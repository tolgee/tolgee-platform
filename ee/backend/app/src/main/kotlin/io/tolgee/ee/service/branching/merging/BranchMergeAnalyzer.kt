package io.tolgee.ee.service.branching.merging

import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.BranchMergeChange
import io.tolgee.model.branching.BranchMergeFilters
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeChangeType
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class BranchMergeAnalyzer(
  private val branchMergeKeyLoader: BranchMergeKeyLoader,
) {
  @Transactional
  fun compute(merge: BranchMerge): MutableList<BranchMergeChange> {
    val loaded = branchMergeKeyLoader.load(merge)
    val snapshots = loaded.snapshots.withOneRowPerBranchKey(merge, loaded)
    val sourceKeys = loaded.sourceKeys
    val targetKeys = loaded.targetKeys

    val changes = mutableListOf<BranchMergeChange>()

    val sourceById = sourceKeys.associateBy { it.id }
    val targetById = targetKeys.associateBy { it.id }
    // A snapshot's branchKeyId/originalKeyId may be a negative sentinel from an admin import whose baseline
    // key wasn't exported (see EntityGraphDeserializer.remapKeyId). It never equals a live key id, so these
    // lookups miss and the snapshot correctly takes the deleted path.
    val snapshotBySourceKeyId = snapshots.associateBy { merge.sourceKeyIdOf(it) }
    val snapshotTargetIds = snapshots.map { merge.targetKeyIdOf(it) }.toSet()
    val sourceBySignature = sourceKeys.groupBy { KeySignature(it.namespace?.name, it.name) }
    val targetBySignature = targetKeys.groupBy { KeySignature(it.namespace?.name, it.name) }
    val snapshotsBySignature = snapshots.groupBy { KeySignature(it.namespace, it.name) }

    // Fallback mapping for source keys that were deleted and recreated
    val fallbackBySourceKeyId =
      snapshotsBySignature
        .mapNotNull { (signature, snapshotGroup) ->
          if (snapshotGroup.size != 1) return@mapNotNull null
          val snapshot = snapshotGroup.single()
          if (sourceById.containsKey(merge.sourceKeyIdOf(snapshot))) return@mapNotNull null
          val sourceGroup = sourceBySignature[signature] ?: return@mapNotNull null
          if (sourceGroup.size != 1) return@mapNotNull null
          val sourceKey = sourceGroup.single()
          if (snapshotBySourceKeyId.containsKey(sourceKey.id)) return@mapNotNull null
          merge.sourceKeyIdOf(snapshot) to sourceKey
        }.toMap()
    val fallbackSourceKeyIds = fallbackBySourceKeyId.values.map { it.id }.toSet()

    // Fallback mapping for target keys that were deleted and recreated with the same name/namespace
    val fallbackTargetByTargetKeyId =
      snapshotsBySignature
        .mapNotNull { (signature, snapshotGroup) ->
          if (snapshotGroup.size != 1) return@mapNotNull null
          val snapshot = snapshotGroup.single()
          // Only use fallback if the original target key is actually missing (deleted)
          if (targetById.containsKey(merge.targetKeyIdOf(snapshot))) return@mapNotNull null
          val targetGroup = targetBySignature[signature] ?: return@mapNotNull null
          if (targetGroup.size != 1) return@mapNotNull null
          val targetKey = targetGroup.single()
          if (snapshotTargetIds.contains(targetKey.id)) return@mapNotNull null
          merge.targetKeyIdOf(snapshot) to targetKey
        }.toMap()

    val knownTargetIds = snapshotTargetIds + fallbackTargetByTargetKeyId.values.map { it.id }

    // Keys created after branching
    sourceKeys.forEach { key ->
      if (!snapshotBySourceKeyId.containsKey(key.id) && !fallbackSourceKeyIds.contains(key.id)) {
        val signature = KeySignature(key.namespace?.name, key.name)
        val targetKey = targetBySignature[signature]?.singleOrNull()
        val targetIsNew = targetKey != null && !knownTargetIds.contains(targetKey.id)
        if (targetIsNew) {
          changes.add(
            BranchMergeChange().apply {
              branchMerge = merge
              sourceKey = key
              this.targetKey = targetKey
              change = BranchKeyMergeChangeType.CONFLICT
            },
          )
          return@forEach
        }
        changes.add(
          BranchMergeChange().apply {
            branchMerge = merge
            sourceKey = key
            change = BranchKeyMergeChangeType.ADD
            resolution = BranchKeyMergeResolutionType.SOURCE
          },
        )
      }
    }

    snapshots.forEach { snapshot ->
      val sourceKeyId = merge.sourceKeyIdOf(snapshot)
      val targetKeyId = merge.targetKeyIdOf(snapshot)
      val sourceKey = sourceById[sourceKeyId] ?: fallbackBySourceKeyId[sourceKeyId]
      val targetKey = targetById[targetKeyId] ?: fallbackTargetByTargetKeyId[targetKeyId]

      when {
        sourceKey == null && targetKey == null -> {
          // deleted on both branches -> nothing to merge
        }

        sourceKey == null && targetKey != null -> {
          val targetChanged = targetKey.hasChanged(snapshot)
          if (!targetChanged) {
            // source deleted key
            changes.add(
              BranchMergeChange().apply {
                branchMerge = merge
                this.targetKey = targetKey
                change = BranchKeyMergeChangeType.DELETE
                resolution = BranchKeyMergeResolutionType.SOURCE
              },
            )
          }
        }

        sourceKey != null && targetKey == null -> {
          val sourceChanged = sourceKey.hasChanged(snapshot)
          if (sourceChanged) {
            // target deleted key but source modified -> treat as addition back
            changes.add(
              BranchMergeChange().apply {
                branchMerge = merge
                this.sourceKey = sourceKey
                change = BranchKeyMergeChangeType.ADD
                resolution = BranchKeyMergeResolutionType.SOURCE
              },
            )
          }
        }

        sourceKey != null && targetKey != null -> {
          val sourceChanged = sourceKey.hasChanged(snapshot)
          val targetChanged = targetKey.hasChanged(snapshot)
          // Check if target key was deleted and recreated (different ID from snapshot)
          val targetRecreated = targetKey.id != targetKeyId

          when {
            sourceChanged && targetChanged -> {
              if (sourceKey.isConflicting(targetKey, snapshot)) {
                changes.add(
                  BranchMergeChange().apply {
                    branchMerge = merge
                    this.sourceKey = sourceKey
                    this.targetKey = targetKey
                    change = BranchKeyMergeChangeType.CONFLICT
                  },
                )
              } else {
                changes.add(
                  BranchMergeChange().apply {
                    branchMerge = merge
                    this.sourceKey = sourceKey
                    this.targetKey = targetKey
                    change = BranchKeyMergeChangeType.UPDATE
                    resolution = BranchKeyMergeResolutionType.SOURCE
                  },
                )
              }
            }

            sourceChanged -> {
              changes.add(
                BranchMergeChange().apply {
                  branchMerge = merge
                  this.sourceKey = sourceKey
                  this.targetKey = targetKey
                  change = BranchKeyMergeChangeType.UPDATE
                  resolution = BranchKeyMergeResolutionType.SOURCE
                },
              )
            }

            targetChanged || targetRecreated -> {
              // If target was recreated even without content changes, treat as UPDATE
              // This ensures the recreation is properly tracked in the merge
              if (targetRecreated) {
                changes.add(
                  BranchMergeChange().apply {
                    branchMerge = merge
                    this.sourceKey = sourceKey
                    this.targetKey = targetKey
                    change = BranchKeyMergeChangeType.UPDATE
                    resolution = BranchKeyMergeResolutionType.TARGET
                  },
                )
              }
              // Otherwise: target changed, source not -> keep target state (no change needed)
            }
          }
        }
      }
    }

    val snapshotByRecreatedSourceKeyId =
      fallbackBySourceKeyId.entries.associate { (oldId, key) -> key.id to snapshotBySourceKeyId[oldId] }
    changes.keepExcludedOf(merge)
    return changes
      .filter {
        val sourceKeyId = it.sourceKey?.id
        val snapshot = snapshotBySourceKeyId[sourceKeyId] ?: snapshotByRecreatedSourceKeyId[sourceKeyId]
        it.excluded || merge.filters.accepts(it, snapshot)
      }.toMutableList()
  }

  /**
   * On a refresh the merge still has its previous changes. An excluded key stays listed even when the filters
   * hide it, otherwise it would come back as included once they offer it again.
   */
  private fun List<BranchMergeChange>.keepExcludedOf(merge: BranchMerge) {
    val excluded = merge.changes.filter { it.excluded }
    val sourceIds = excluded.mapNotNull { it.sourceKey?.id }.toSet()
    val targetIds = excluded.mapNotNull { it.targetKey?.id }.toSet()
    filter { it.sourceKey?.id in sourceIds || it.targetKey?.id in targetIds }.forEach { it.excluded = true }
  }

  /**
   * A branch created while its origin had an active and a trashed key of one name got a row for each of them.
   * The row of the trashed key would look like a deletion on the origin.
   */
  private fun List<KeySnapshot>.withOneRowPerBranchKey(
    merge: BranchMerge,
    loaded: BranchMergeKeyLoader.Loaded,
  ): List<KeySnapshot> {
    val originKeys = if (merge.isUpdate) loaded.sourceKeys else loaded.targetKeys
    val originIds = originKeys.map { it.id }.toSet()
    return groupBy { it.branchKeyId }.values.map { rows ->
      rows.firstOrNull { it.originalKeyId in originIds } ?: rows.first()
    }
  }
}

// A disabled translation cannot be reviewed, so waiting for a review would hold its key back forever.
private val READY_TO_PROMOTE = setOf(TranslationState.REVIEWED, TranslationState.DISABLED)

private fun BranchMergeFilters.accepts(
  change: BranchMergeChange,
  snapshot: KeySnapshot?,
): Boolean {
  if (change.change == BranchKeyMergeChangeType.DELETE) return acceptsTags(change.targetKey)
  if (existingKeysOnly && change.change == BranchKeyMergeChangeType.ADD) return false
  val sourceKey = change.sourceKey ?: return true
  if (!acceptsTags(sourceKey)) return false
  if (!reviewedOnly) return true
  return sourceKey.translations.all { translation ->
    val snapshotTranslation = snapshot?.translations?.find { it.language == translation.language.tag }
    if (translation.text.isNullOrEmpty() && snapshotTranslation?.value.isNullOrEmpty()) return@all true
    val changed = snapshotTranslation == null || translation.hasChanged(snapshotTranslation)
    !changed || translation.state in READY_TO_PROMOTE
  }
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
