package io.tolgee.formats.pdf

import kotlin.math.max
import kotlin.math.min

/**
 * Finds vector figures (diagrams, charts) and formulas. Their short labels would otherwise turn into dozens
 * of one-word translation keys, so the region is rendered as an image and its text leaves the body flow.
 */
internal object FigureDetector {
  private const val MAX_LABEL_LENGTH = 40
  private const val MAX_FIGURE_TEXT = 150
  private const val MIN_DRAWINGS = 3
  private val WORD = Regex("\\p{L}{3,}")
  private const val MATH_OPERATORS = "=+\u2212\u00D7\u00F7\u2211\u220F\u222B\u221A\u2264\u2265\u00B1\u221E\u22C5<>"

  class Figure(
    val box: Box,
    val lines: Set<TextLine>,
  )

  fun detect(
    page: PageContent,
    lines: List<TextLine>,
    tableBoxes: List<Box>,
    bodySize: Float,
  ): List<Figure> {
    val figures =
      drawingClusters(page, tableBoxes).mapNotNull { box ->
        val inside = lines.filter { box.contains(it.box.centerX, it.box.centerY) }
        figureOf(box, inside, bodySize)
      }
    val taken = figures.flatMap { it.lines }.toSet()
    return figures + formulas(lines.filterNot { it in taken })
  }

  private fun figureOf(
    box: Box,
    inside: List<TextLine>,
    bodySize: Float,
  ): Figure? {
    // Running text, titles and text-heavy shaded areas stay text: only short labels belong to a figure.
    if (inside.any { it.text.length > MAX_LABEL_LENGTH || it.size >= 1.2f * bodySize }) return null
    if (inside.sumOf { it.text.length } > MAX_FIGURE_TEXT) return null
    val region = inside.map { it.box }.fold(box, Box::union)
    return Figure(region, inside.toSet())
  }

  /**
   * shortcut: a small borderless table on zebra-striped rows (3+ shaded rectangles, little text) is rendered as an
   * image too, check for text aligned in columns inside the cluster if that shows up in real files
   */
  private fun drawingClusters(
    page: PageContent,
    tableBoxes: List<Box>,
  ): List<Box> {
    val pageArea = page.width * page.height
    val drawings =
      page.drawings.filter { drawing ->
        drawing.width * (drawing.bottom - drawing.top) < 0.5f * pageArea &&
          tableBoxes.none { it.contains(drawing.centerX, drawing.centerY) }
      }
    val parent = IntArray(drawings.size) { it }

    fun find(index: Int): Int {
      var current = index
      while (parent[current] != current) {
        parent[current] = parent[parent[current]]
        current = parent[current]
      }
      return current
    }

    for (a in drawings.indices) {
      for (b in a + 1 until drawings.size) {
        if (near(drawings[a], drawings[b])) parent[find(a)] = find(b)
      }
    }
    return drawings.indices
      .groupBy(::find)
      .values
      .filter { it.size >= MIN_DRAWINGS }
      .map { members -> members.map { drawings[it] }.reduce(Box::union) }
      .filter { it.width >= 30f && it.bottom - it.top >= 20f && it.width * (it.bottom - it.top) < 0.5f * pageArea }
  }

  private fun near(
    a: Box,
    b: Box,
  ) = a.left <= b.right + 4f && b.left <= a.right + 4f && a.top <= b.bottom + 4f && b.top <= a.bottom + 4f

  /** Stacked lines without real words (fractions, sums, indices) that contain a math operator. */
  private fun formulas(lines: List<TextLine>): List<Figure> {
    val groups = mutableListOf<MutableList<TextLine>>()
    for (line in lines.filter { !WORD.containsMatchIn(it.text) }.sortedBy { it.box.top }) {
      val group = groups.firstOrNull { group -> isNextTo(group.map { it.box }.reduce(Box::union), line) }
      if (group != null) {
        group += line
        continue
      }
      groups += mutableListOf(line)
    }
    return groups
      .filter { group -> group.size >= 3 && group.any { line -> line.text.any { it in MATH_OPERATORS } } }
      .map { group -> Figure(group.map { it.box }.reduce(Box::union), group.toSet()) }
  }

  private fun isNextTo(
    group: Box,
    line: TextLine,
  ): Boolean {
    val gapY = max(line.box.top - group.bottom, group.top - line.box.bottom)
    val gapX = max(line.box.left - group.right, group.left - line.box.right)
    return gapY <= line.size && gapX <= 3 * min(line.size, 12f)
  }
}
