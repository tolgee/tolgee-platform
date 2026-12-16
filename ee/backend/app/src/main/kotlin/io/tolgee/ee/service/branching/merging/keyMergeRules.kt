package io.tolgee.ee.service.branching.merging

import io.tolgee.ee.data.branching.KeySignature
import io.tolgee.model.branching.snapshot.KeySnapshot
import io.tolgee.model.enums.BranchKeyMergeResolutionType
import io.tolgee.model.key.Key
import io.tolgee.service.branching.chooseThreeWay

fun mergeKeySignature(
  source: Key,
  target: Key,
  snapshot: KeySnapshot?,
  resolution: BranchKeyMergeResolutionType,
): KeySignature {
  val name = chooseThreeWay(source.name, target.name, snapshot?.name, resolution) ?: target.name
  // chooseThreeWay reads null as "no value", but here it is the default namespace.
  val namespace =
    chooseThreeWay(
      source.namespace?.name.orEmpty(),
      target.namespace?.name.orEmpty(),
      snapshot?.let { it.namespace.orEmpty() },
      resolution,
    )
  return KeySignature(namespace?.ifEmpty { null }, name)
}

/** Without a baseline nothing tells what either side changed, so keeping the target means all of it. */
fun keepsWholeTarget(
  snapshot: KeySnapshot?,
  resolution: BranchKeyMergeResolutionType,
) = snapshot == null && resolution == BranchKeyMergeResolutionType.TARGET
