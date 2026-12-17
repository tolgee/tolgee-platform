package io.tolgee.service.branching

import io.tolgee.model.enums.BranchKeyMergeResolutionType

fun <T> chooseThreeWay(
  source: T?,
  target: T?,
  base: T?,
  resolution: BranchKeyMergeResolutionType,
): T? =
  when {
    source == target -> source
    source == base -> target
    target == base -> source
    resolution == BranchKeyMergeResolutionType.SOURCE -> source
    else -> target
  }

fun <T> isConflictingThreeWay(
  source: T?,
  target: T?,
  base: T?,
): Boolean = source != target && source != base && target != base

fun <T> mergeSetsWithBase(
  snapshot: Set<T>,
  source: Set<T>,
  target: Set<T>,
): Set<T> {
  val removedBySource = snapshot - source
  val removedByTarget = snapshot - target
  return (source + target) - (removedBySource + removedByTarget)
}

/** An entry removed on one side but changed on the other is kept: nobody is asked about such a conflict. */
fun <K, V> mergeByKey(
  snapshot: Map<K, V>,
  source: Map<K, V>,
  target: Map<K, V>,
  resolution: BranchKeyMergeResolutionType,
): Map<K, V> {
  val keys = snapshot.keys + source.keys + target.keys
  return buildMap {
    keys.forEach { key ->
      val chosen = chooseThreeWay(source[key], target[key], snapshot[key], resolution)
      val changedOnOneSide = (source[key] ?: target[key])?.takeIf { it != snapshot[key] }
      (chosen ?: changedOnOneSide)?.let { put(key, it) }
    }
  }
}
