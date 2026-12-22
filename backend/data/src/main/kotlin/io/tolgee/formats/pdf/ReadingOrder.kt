package io.tolgee.formats.pdf

import kotlin.math.max
import kotlin.math.min

internal object ReadingOrder {
  /**
   * Recursive XY cut: split at the widest vertical gutter if one runs through the whole region, otherwise
   * cut into horizontal bands and regroup consecutive bands that share a gutter (the body of a two column
   * page under a full width title), then recurse into each group.
   */
  fun of(
    blocks: List<Block>,
    minGutter: Float,
  ): List<Block> {
    if (blocks.size <= 1) return blocks
    val gutter = Coverage.of(blocks).widestGap(minGutter)
    if (gutter != null) {
      val (left, right) = blocks.partition { it.box.right <= gutter }
      return of(left, minGutter) + of(right, minGutter)
    }
    val groups = groupBands(bands(blocks), minGutter)
    if (groups.size <= 1) return blocks.sortedWith(compareBy({ it.box.top }, { it.box.left }))
    return groups.flatMap { of(it, minGutter) }
  }

  private fun bands(blocks: List<Block>): List<List<Block>> {
    val bands = mutableListOf<MutableList<Block>>()
    var bandBottom = Float.NEGATIVE_INFINITY
    for (block in blocks.sortedBy { it.box.top }) {
      if (bands.isNotEmpty() && block.box.top < bandBottom - 0.5f) {
        bands.last() += block
        bandBottom = max(bandBottom, block.box.bottom)
        continue
      }
      bands += mutableListOf(block)
      bandBottom = block.box.bottom
    }
    return bands
  }

  private fun groupBands(
    bands: List<List<Block>>,
    minGutter: Float,
  ): List<List<Block>> {
    val groups = mutableListOf<Pair<MutableList<Block>, Coverage>>()
    for (band in bands) {
      val last = groups.lastOrNull()
      val joined = last?.second?.copy()?.apply { band.forEach { add(it.box) } }
      if (last != null && joined?.widestGap(minGutter) != null) {
        last.first += band
        groups[groups.lastIndex] = last.first to joined
        continue
      }
      groups += band.toMutableList() to Coverage.of(band)
    }
    return groups.map { it.first }
  }

  /** Union of the horizontal extents of blocks, as sorted disjoint intervals. */
  private class Coverage private constructor(
    private val intervals: MutableList<Pair<Float, Float>>,
  ) {
    fun copy() = Coverage(intervals.toMutableList())

    fun add(box: Box) {
      var left = box.left
      var right = box.right
      intervals.removeAll { (start, end) ->
        val overlaps = start <= right && end >= left
        if (overlaps) {
          left = min(left, start)
          right = max(right, end)
        }
        overlaps
      }
      intervals += left to right
      intervals.sortBy { it.first }
    }

    /** Middle of the widest gap between covered intervals, if at least [minWidth] wide. */
    fun widestGap(minWidth: Float): Float? =
      intervals
        .zipWithNext { a, b -> (b.first - a.second) to (a.second + b.first) / 2 }
        .filter { it.first >= minWidth }
        .maxByOrNull { it.first }
        ?.second

    companion object {
      fun of(blocks: List<Block>) = Coverage(mutableListOf()).apply { blocks.forEach { add(it.box) } }
    }
  }
}
