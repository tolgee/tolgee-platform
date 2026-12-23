package io.tolgee.ee.service.branching.merging

import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.key.Key

/**
 * Pairs keys with their snapshot the way [BranchMergeAnalyzer] does: a key that was deleted and created again has a
 * new ID, so its snapshot is found by the ID of the other key, or by the name when both were created again.
 */
class KeySnapshotLookup(
  snapshots: Collection<KeySnapshot>,
) {
  private val byTargetKeyId = snapshots.associateBy { it.originalKeyId }
  private val bySourceKeyId = snapshots.associateBy { it.branchKeyId }
  private val byName = snapshots.associateBy { it.namespace to it.name }

  fun find(
    sourceKey: Key?,
    targetKey: Key?,
  ): KeySnapshot? =
    byTargetKeyId[targetKey?.id]
      ?: bySourceKeyId[sourceKey?.id]
      ?: byName[sourceKey?.namespace?.name to sourceKey?.name]
}
