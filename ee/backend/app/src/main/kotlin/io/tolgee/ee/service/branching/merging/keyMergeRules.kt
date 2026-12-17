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
) = KeySignature(
  chooseThreeWay(source.namespace?.name, target.namespace?.name, snapshot?.namespace, resolution),
  chooseThreeWay(source.name, target.name, snapshot?.name, resolution) ?: target.name,
)

fun keepsWholeTarget(
  snapshot: KeySnapshot?,
  resolution: BranchKeyMergeResolutionType,
) = snapshot == null && resolution == BranchKeyMergeResolutionType.TARGET
