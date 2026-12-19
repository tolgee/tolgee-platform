package io.tolgee.formats.pdf

import kotlin.math.abs

/**
 * Finds tables drawn with ruled lines: connected horizontal and vertical rules form a grid, a missing
 * inner rule means a merged cell.
 *
 * shortcut: tables without vertical rules (only horizontal lines, or no lines at all) stay plain paragraphs,
 * add alignment based detection when such price lists show up in the pilot
 */
internal object TableDetector {
  private const val TOLERANCE = 2f

  class CellArea(
    val row: Int,
    val col: Int,
    val colSpan: Int,
    var verticalMerge: VerticalMerge,
    var area: Box,
  )

  class DetectedTable(
    val box: Box,
    val xs: List<Float>,
    val rowCount: Int,
    val cells: List<CellArea>,
  )

  fun detect(segments: List<Segment>): List<DetectedTable> {
    val horizontal = mergeCollinear(segments.filter { it.isHorizontal }, horizontal = true)
    val vertical = mergeCollinear(segments.filterNot { it.isHorizontal }, horizontal = false)
    val all = horizontal + vertical
    val parent = IntArray(all.size) { it }

    fun find(index: Int): Int {
      var current = index
      while (parent[current] != current) {
        parent[current] = parent[parent[current]]
        current = parent[current]
      }
      return current
    }

    horizontal.forEachIndexed { h, hSegment ->
      vertical.forEachIndexed { v, vSegment ->
        if (touches(hSegment, vSegment)) parent[find(h)] = find(horizontal.size + v)
      }
    }
    return all.indices
      .groupBy(::find)
      .values
      .mapNotNull { members -> grid(members.map { all[it] }) }
  }

  private fun grid(segments: List<Segment>): DetectedTable? {
    val hs = segments.filter { it.isHorizontal }
    val vs = segments.filterNot { it.isHorizontal }
    val xs = cluster(vs.map { it.x1 })
    // Vertical rules running past the last horizontal one close a row cut off at the page end.
    val ys = cluster(hs.map { it.y1 } + listOfNotNull(vs.minOfOrNull { it.y1 }, vs.maxOfOrNull { it.y2 }))
    // A single column of boxes reads fine as paragraphs, and page frames would otherwise swallow the page.
    if (xs.size < 3 || ys.size < 2) return null

    fun middle(
      values: List<Float>,
      index: Int,
    ) = (values[index] + values[index + 1]) / 2

    fun verticalRule(
      xIndex: Int,
      row: Int,
    ) = vs.any { abs(it.x1 - xs[xIndex]) <= TOLERANCE && it.y1 <= middle(ys, row) && it.y2 >= middle(ys, row) }

    fun horizontalRule(
      yIndex: Int,
      col: Int,
    ) = hs.any { abs(it.y1 - ys[yIndex]) <= TOLERANCE && it.x1 <= middle(xs, col) && it.x2 >= middle(xs, col) }

    val cells = mutableListOf<CellArea>()
    val byPosition = mutableMapOf<Pair<Int, Int>, CellArea>()
    for (row in 0 until ys.size - 1) {
      var col = 0
      while (col < xs.size - 1) {
        var span = 1
        while (col + span < xs.size - 1 && !verticalRule(col + span, row)) span++
        val continuesAbove = row > 0 && !horizontalRule(row, col) && byPosition[row - 1 to col] != null
        val cell =
          CellArea(
            row = row,
            col = col,
            colSpan = span,
            verticalMerge = VerticalMerge.CONTINUE.takeIf { continuesAbove } ?: VerticalMerge.NONE,
            area = Box(xs[col], ys[row], xs[col + span], ys[row + 1]),
          )
        if (continuesAbove) extendDown(byPosition, cell)
        cells += cell
        byPosition[row to col] = cell
        col += span
      }
    }
    return DetectedTable(Box(xs.first(), ys.first(), xs.last(), ys.last()), xs, ys.size - 1, cells)
  }

  private fun extendDown(
    byPosition: Map<Pair<Int, Int>, CellArea>,
    cell: CellArea,
  ) {
    var top = byPosition[cell.row - 1 to cell.col] ?: return
    while (top.verticalMerge == VerticalMerge.CONTINUE) top = byPosition[top.row - 1 to top.col] ?: return
    top.verticalMerge = VerticalMerge.START
    top.area = top.area.union(cell.area)
  }

  private fun touches(
    h: Segment,
    v: Segment,
  ) = v.x1 >= h.x1 - TOLERANCE && v.x1 <= h.x2 + TOLERANCE && h.y1 >= v.y1 - TOLERANCE && h.y1 <= v.y2 + TOLERANCE

  private fun cluster(values: List<Float>): List<Float> {
    val clusters = mutableListOf<MutableList<Float>>()
    for (value in values.sorted()) {
      val last = clusters.lastOrNull()
      if (last != null && value - last.last() <= TOLERANCE) {
        last += value
        continue
      }
      clusters += mutableListOf(value)
    }
    return clusters.map { it.average().toFloat() }
  }

  /** Cell borders are usually drawn per cell, join the pieces of one rule. */
  private fun mergeCollinear(
    segments: List<Segment>,
    horizontal: Boolean,
  ): List<Segment> {
    fun key(segment: Segment) = segment.y1.takeIf { horizontal } ?: segment.x1

    fun start(segment: Segment) = segment.x1.takeIf { horizontal } ?: segment.y1

    fun end(segment: Segment) = segment.x2.takeIf { horizontal } ?: segment.y2

    val merged = mutableListOf<Segment>()
    for (segment in segments.sortedWith(compareBy(::key, ::start))) {
      val last = merged.lastOrNull()
      if (last != null && abs(key(last) - key(segment)) <= 1f && start(segment) <= end(last) + TOLERANCE) {
        merged[merged.lastIndex] =
          when {
            horizontal -> last.copy(x2 = maxOf(last.x2, segment.x2))
            else -> last.copy(y2 = maxOf(last.y2, segment.y2))
          }
        continue
      }
      merged += segment
    }
    return merged
  }
}
