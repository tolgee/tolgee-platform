package io.tolgee.ee.service.branching.merging

import io.tolgee.model.branching.snapshot.KeySnapshot

class KeySnapshotLookup(
  snapshots: Collection<KeySnapshot>,
) {
  private val byTargetKeyId = snapshots.associateBy { it.originalKeyId }
  private val bySourceKeyId = snapshots.associateBy { it.branchKeyId }

  /**
   * A target key that was deleted and created again has a new ID, so its snapshot is found only by the source key.
   * Null when the key was created in both branches.
   */
  fun find(
    sourceKeyId: Long?,
    targetKeyId: Long?,
  ): KeySnapshot? = byTargetKeyId[targetKeyId] ?: bySourceKeyId[sourceKeyId]
}
