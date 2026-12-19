package io.tolgee.formats.pdf

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal sealed interface Block {
  val box: Box
}

/** A run of glyphs on one baseline, not crossing a column gutter. */
internal class TextLine(
  val glyphs: List<Glyph>,
) : Block {
  private val visible = glyphs.filterNot { it.isSpace }
  override val box = visible.map { it.box }.reduce(Box::union)
  val baseline = visible.first().baseline
  val size =
    visible
      .groupingBy { it.style.size }
      .eachCount()
      .maxBy { it.value }
      .key
  val allBold get() = visible.all { it.style.bold }
  val text by lazy { newRuns().joinToString("") { it.text } }

  fun newRuns() = TextLines.runsOf(glyphs)
}

internal class TableBlock(
  override val box: Box,
  val table: Table,
) : Block

internal class ImageBlock(
  val image: PageImage,
) : Block {
  override val box get() = image.box
}

internal object TextLines {
  /** Gap between glyphs on one baseline, in font sizes, that splits them into separate lines (columns, cells). */
  private const val FRAGMENT_GAP = 1.0f
  private const val SPACE_GAP = 0.15f
  private val MULTIPLE_SPACES = Regex(" {2,}")
  private val LEADER_END = Regex("(?:[.\\u2026\\u00B7_]\\s*){3,}$")
  private val PAGE_REFERENCE = Regex("\\d{1,4}|[ivxlc]{1,6}", RegexOption.IGNORE_CASE)

  private const val BULLETS =
    "[\\u2022\\u25E6\\u25AA\\u25AB\\u2023\\u25CF\\u25CB\\u25A0\\u25A1\\u2043\\u2219\\u00B7\\u2013\\u2014" +
      "\\u27A2\\u2713\\u2714\\uF0B7\\uF0A7\\uF0FC\\uF0D8\\uF076*\\-]"

  // shortcut: a wrapped line starting with "2019. " looks like a numbered item, check the previous line's punctuation if that shows up
  private val LIST_MARKER = Regex("^\\s*(?:($BULLETS)|(\\d{1,3})[.)]|([a-z])[.)])(?:\\s+|$)")

  fun build(glyphs: List<Glyph>): List<TextLine> {
    val rows = mutableListOf<MutableList<Glyph>>()
    for (glyph in glyphs.sortedBy { it.baseline }) {
      val row = rows.lastOrNull()
      // shortcut: superscripts get their own row and so their own paragraph, attach them by x-overlap if footnotes matter
      if (row != null &&
        abs(glyph.baseline - row.first().baseline) <= max(1f, 0.3f * min(glyph.size, row.first().size))
      ) {
        row += glyph
        continue
      }
      rows += mutableListOf(glyph)
    }
    return rows.flatMap { row -> fragments(row.sortedBy { it.box.left }) }
  }

  fun listMarker(
    text: String,
    markerLeft: Float,
  ): Pair<ListMarker, Int>? {
    val match = LIST_MARKER.find(text) ?: return null
    val (bullet, number, letter) = match.destructured
    val marker =
      when {
        bullet.isNotEmpty() -> ListMarker(ListFormat.BULLET, 1, markerLeft)
        number.isNotEmpty() -> ListMarker(ListFormat.DECIMAL, number.toInt(), markerLeft)
        else -> ListMarker(ListFormat.LOWER_LETTER, letter[0] - 'a' + 1, markerLeft)
      }
    return marker to match.value.length
  }

  fun runsOf(glyphs: List<Glyph>): MutableList<Run> {
    val runs = mutableListOf<Run>()
    var previous: Glyph? = null
    for (glyph in glyphs) {
      val gap = previous?.let { glyph.box.left - it.box.right } ?: 0f
      val needsSpace = previous != null && !previous.isSpace && !glyph.isSpace && gap > SPACE_GAP * glyph.size
      val text = " ".takeIf { needsSpace }.orEmpty() + glyph.text.replace('\t', ' ')
      previous = glyph
      val last = runs.lastOrNull()
      if (last != null && (last.style == glyph.style || glyph.isSpace)) {
        last.text += text
        continue
      }
      runs += Run(text, glyph.style)
    }
    runs.forEach { it.text = it.text.replace(MULTIPLE_SPACES, " ") }
    return runs
  }

  private fun fragments(row: List<Glyph>): List<TextLine> {
    val fragments = mutableListOf<MutableList<Glyph>>()
    var lastRight = Float.NEGATIVE_INFINITY
    var last: Glyph? = null
    for (glyph in row) {
      if (glyph.isSpace) {
        fragments.lastOrNull()?.add(glyph)
        continue
      }
      if (last != null && isDuplicate(last, glyph)) continue
      if (fragments.isEmpty() || glyph.box.left - lastRight > FRAGMENT_GAP * glyph.size) {
        fragments += mutableListOf<Glyph>()
      }
      fragments.last() += glyph
      lastRight = max(lastRight, glyph.box.right)
      last = glyph
    }
    return mergeListMarkers(fragments.map { TextLine(it.dropLastWhile { glyph -> glyph.isSpace }) })
  }

  /** Fake bold is often drawn as the same glyph twice with a tiny offset. */
  private fun isDuplicate(
    a: Glyph,
    b: Glyph,
  ) = a.text == b.text && abs(a.box.left - b.box.left) < 1f && abs(a.baseline - b.baseline) < 1f

  private fun mergeListMarkers(fragments: List<TextLine>): List<TextLine> {
    val merged = mutableListOf<TextLine>()
    for (fragment in fragments) {
      val previous = merged.lastOrNull()
      if (previous != null && joins(previous, fragment)) {
        merged[merged.lastIndex] = TextLine(previous.glyphs + fragment.glyphs)
        continue
      }
      merged += fragment
    }
    return merged
  }

  private fun joins(
    previous: TextLine,
    next: TextLine,
  ): Boolean {
    if (isMarkerOnly(previous.text) && next.box.left - previous.box.right < 5 * next.size) return true
    // A table of contents entry whose page number sits far right of its dot leader.
    return LEADER_END.containsMatchIn(previous.text) && PAGE_REFERENCE.matches(next.text)
  }

  private fun isMarkerOnly(text: String) = LIST_MARKER.find(text)?.value?.length == text.length
}
