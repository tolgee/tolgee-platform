package io.tolgee.ee.service.branching.merging

import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.ee.data.branching.signature
import io.tolgee.model.branching.BranchMerge
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.key.Key

/** Finds the baseline of a key pair the same way for the preview and for the applied merge. */
class MergeSnapshots(
  private val merge: BranchMerge,
  loadSnapshots: () -> List<KeySnapshot>,
  loadWithBothKeysGone: () -> List<KeySnapshot>,
) {
  private val snapshots by lazy(loadSnapshots)
  private val bySourceKeyId by lazy { snapshots.associateBy { merge.sourceKeyIdOf(it) } }
  private val byTargetKeyId by lazy { snapshots.associateBy { merge.targetKeyIdOf(it) } }
  private val ofRecreatedKeys by lazy {
    loadWithBothKeysGone().associateBy { KeySignature(it.namespace, it.name) }
  }

  fun find(
    source: Key?,
    target: Key?,
  ): KeySnapshot? = byTargetKeyId[target?.id] ?: bySourceKeyId[source?.id] ?: findOfRecreatedKeys(source, target)

  fun findOfRecreatedKeys(
    source: Key?,
    target: Key?,
  ): KeySnapshot? = ofRecreatedKeys[(target ?: source)?.signature]
}
