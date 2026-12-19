package io.tolgee.formats.pdf

import kotlin.math.abs
import kotlin.math.max

/**
 * Finds tables without vertical rules: consecutive rows of several text pieces whose horizontal extents
 * stay in the same column bands. A row with a single piece inside the bands continues the cell above it.
 */
internal object BorderlessTableDetector {
  private const val MIN_ROWS = 3
  private const val MAX_ROW_DISTANCE = 2.5f
  private const val MAX_TWO_COLUMN_TEXT = 40

  class Detected(
    val box: Box,
    /** Rows of cells, each cell the lines in it. */
    val rows: List<List<List<TextLine>>>,
    val columnWidths: List<Float>,
  )

  fun detect(lines: List<TextLine>): List<Detected> {
    val rows = rowsOf(lines)
    val tables = mutableListOf<Detected>()
    var start = 0
    while (start < rows.size) {
      val end = runEnd(rows, start)
      val table = end?.let { tableOf(rows.subList(start, it + 1)) }
      if (table != null) {
        tables += table
        start = end + 1
        continue
      }
      start++
    }
    return tables
  }

  private fun rowsOf(lines: List<TextLine>): List<List<TextLine>> {
    val rows = mutableListOf<MutableList<TextLine>>()
    for (line in lines.sortedBy { it.baseline }) {
      val row = rows.lastOrNull()
      if (row != null && abs(line.baseline - row.first().baseline) <= 0.3f * line.size) {
        row += line
        continue
      }
      rows += mutableListOf(line)
    }
    return rows.map { row -> row.sortedBy { it.box.left } }
  }

  /** Index of the last multi-piece row of the run starting at [start], or null when no run starts there. */
  private fun runEnd(
    rows: List<List<TextLine>>,
    start: Int,
  ): Int? {
    if (rows[start].size < 2) return null
    var bands = bandsOf(rows[start])
    var end = start
    for (index in start + 1 until rows.size) {
      val row = rows[index]
      val size = row.maxOf { it.size }
      if (row.first().baseline - rows[index - 1].first().baseline > MAX_ROW_DISTANCE * size) break
      val joined = bandsOf(bands, row)
      if (joined.size < bands.size) break
      bands = joined
      if (row.size >= 2) end = index
    }
    return end
  }

  private fun tableOf(candidateRows: List<List<TextLine>>): Detected? {
    val rows = withoutRunningTextColumns(candidateRows)
    if (rows.count { it.size >= 2 } < MIN_ROWS) return null
    val bands = rows.fold(emptyList<Pair<Float, Float>>()) { bands, row -> bandsOf(bands, row) }
    if (bands.size < 2) return null
    val pieces = rows.flatten()
    val width = bands.last().second - bands.first().first
    // Two columns of running text look like a two column table, but both of their bands are wide.
    if (bands.size == 2) {
      if (bands.minOf { it.second - it.first } >= 0.2f * width) return null
      if (pieces.map { it.text.length }.average() > MAX_TWO_COLUMN_TEXT) return null
    }

    val tableRows = mutableListOf<List<MutableList<TextLine>>>()
    rows.forEach { row ->
      if (row.size >= 2 || tableRows.isEmpty()) tableRows.add(bands.map { mutableListOf() })
      row.forEach { line -> tableRows.last()[bands.indexOfFirst { line.box.centerX <= it.second }] += line }
    }
    val boundaries =
      listOf(bands.first().first) + bands.zipWithNext { a, b -> (a.second + b.first) / 2 } + bands.last().second
    return Detected(
      box = pieces.map { it.box }.reduce(Box::union),
      rows = tableRows,
      columnWidths = boundaries.zipWithNext { a, b -> b - a },
    )
  }

  /** A table beside a column of running text shares its rows; the justified text column is not part of it. */
  private fun withoutRunningTextColumns(rows: List<List<TextLine>>): List<List<TextLine>> {
    var current = rows
    while (true) {
      val bands = current.fold(emptyList<Pair<Float, Float>>()) { bands, row -> bandsOf(bands, row) }
      if (bands.size < 2) return current
      val edge = listOf(bands.first(), bands.last()).firstOrNull { isRunningText(it, current) } ?: return current
      current =
        current
          .map { row -> row.filterNot { it.box.centerX in edge.first..edge.second } }
          .filter { it.isNotEmpty() }
    }
  }

  private fun isRunningText(
    band: Pair<Float, Float>,
    rows: List<List<TextLine>>,
  ): Boolean {
    val pieces = rows.flatten().filter { it.box.centerX in band.first..band.second }
    if (pieces.size < MIN_ROWS || pieces.map { it.text.length }.average() <= MAX_TWO_COLUMN_TEXT) return false
    val width = band.second - band.first
    return pieces.count { it.box.width >= 0.9f * width } >= 0.6f * pieces.size
  }

  private fun bandsOf(row: List<TextLine>) = bandsOf(emptyList(), row)

  /** Merges the horizontal extents of [row] into [bands], sorted disjoint intervals. */
  private fun bandsOf(
    bands: List<Pair<Float, Float>>,
    row: List<TextLine>,
  ): List<Pair<Float, Float>> {
    val result = bands.toMutableList()
    row.forEach { line ->
      var left = line.box.left
      var right = line.box.right
      result.removeAll { (start, end) ->
        val overlaps = start <= right && end >= left
        if (overlaps) {
          left = minOf(left, start)
          right = max(right, end)
        }
        overlaps
      }
      result += left to right
    }
    return result.sortedBy { it.first }
  }
}
