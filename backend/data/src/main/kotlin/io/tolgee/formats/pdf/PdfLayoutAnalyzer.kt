package io.tolgee.formats.pdf

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Turns positioned glyphs, rules and images into paragraphs, lists, tables and images in reading order. */
internal object PdfLayoutAnalyzer {
  private const val MAX_UNMAPPED_RATIO = 0.3
  private const val HEADER_FOOTER_ZONE = 0.1f
  private const val TERMINAL_PUNCTUATION = ".!?:;)\"\u201D"
  private val DIGITS = Regex("\\d+")
  private val PAGE_NUMBER =
    Regex("^\\W*(page\\s*)?(\\d{1,4}|[ivxlc]{1,6})(\\s*(of|/)\\s*\\d{1,4})?\\W*$", RegexOption.IGNORE_CASE)
  private const val MAX_EMPTY_CELL_RATIO = 0.4
  private val HYPHENATED_WORD = Regex("\\p{L}+(?:-\\p{L}+)+")
  private val COMPOUND_PREFIXES = setOf("self", "well", "cross", "half")
  private val PAGE_REFERENCE = "(?:\\d{1,4}|[ivxlc]{1,6})"
  private val LEADER_SUFFIX =
    Regex(
      "\\s*(?:(?:[.\u2026\u00B7_]\\s*){4,}$PAGE_REFERENCE?|(?:[.\u2026\u00B7_]\\s*){3,}$PAGE_REFERENCE)\\s*$",
      RegexOption.IGNORE_CASE,
    )

  /** Renders a region of a page (0-based index, page coordinates) to PNG, null when that fails. */
  fun interface RegionRenderer {
    fun render(
      pageIndex: Int,
      region: Box,
    ): ByteArray?
  }

  private class PageBlocks(
    val page: PageContent,
    var lines: List<TextLine>,
    val others: List<Block>,
  )

  fun analyze(
    pages: List<PageContent>,
    renderer: RegionRenderer,
  ): DocModel {
    validateTextLayer(pages)
    val bodySize = bodyFontSize(pages)
    val compounds = compoundsOf(pages)
    val pageBlocks =
      pages.map {
        PdfContentReader.checkInterrupted()
        blocksOf(it, bodySize, compounds, renderer)
      }
    pageBlocks.forEach { removePageNumbers(it) }
    val (header, footer) = removeRepeatedHeadersAndFooters(pageBlocks)
    val pageItems =
      pageBlocks.map { blocks ->
        PdfContentReader.checkInterrupted()
        val ordered = readingOrder(blocks.lines + blocks.others, max(bodySize, 6f))
        paragraphsOf(ordered, compounds).also { items -> assignHeadings(items, bodySize) }
      }
    val items = joinPages(pageItems, compounds)
    assignListLevels(items)
    val first = pages.first()
    return DocModel(first.width, first.height, margins(pageBlocks), items, header, footer)
  }

  private fun validateTextLayer(pages: List<PageContent>) {
    val textGlyphs = pages.sumOf { page -> page.glyphs.count { !it.isSpace } }
    if (textGlyphs == 0) {
      throw PdfConversionException(
        PdfConversionException.Reason.NO_TEXT_LAYER,
        "The PDF contains no text layer. Scanned documents need OCR, which is not supported.",
      )
    }
    val unmapped = pages.sumOf { it.unmappedGlyphCount }
    if (unmapped > MAX_UNMAPPED_RATIO * (textGlyphs + unmapped)) {
      throw PdfConversionException(
        PdfConversionException.Reason.NO_TEXT_LAYER,
        "The text of the PDF cannot be decoded, its fonts have no Unicode mapping.",
      )
    }
  }

  private fun bodyFontSize(pages: List<PageContent>): Float =
    pages
      .flatMap { page -> page.glyphs.filterNot { it.isSpace } }
      .groupingBy { it.style.size }
      .eachCount()
      .maxBy { it.value }
      .key

  /** Hyphenated words as written inside lines, to keep the hyphen when such a word breaks at a line end. */
  private fun compoundsOf(pages: List<PageContent>): Set<String> =
    pages
      .flatMap { page -> TextLines.build(page.glyphs) }
      .flatMap { line -> HYPHENATED_WORD.findAll(line.text).map { it.value.lowercase() } }
      .toSet()

  private fun blocksOf(
    page: PageContent,
    bodySize: Float,
    compounds: Set<String>,
    renderer: RegionRenderer,
  ): PageBlocks {
    val direction =
      page.glyphs
        .groupingBy { it.direction }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
    // shortcut: text in other directions (rotated diagram labels, vertical side notes) is dropped, give it its own text frame if it matters
    var flowGlyphs = page.glyphs.filter { it.direction == direction }
    val tables =
      TableDetector.detect(page.segments).mapNotNull { detected ->
        val inside = flowGlyphs.filter { detected.box.contains(it.box.centerX, it.box.centerY) }
        val (table, used) = tableOf(detected, inside, compounds) ?: return@mapNotNull null
        flowGlyphs = flowGlyphs - used
        TableBlock(detected.box, table)
      }
    var lines = TextLines.build(flowGlyphs)
    val figures =
      FigureDetector.detect(page, lines, tables.map { it.box }, bodySize).mapNotNull { figure ->
        val png = renderer.render(page.index, figure.box) ?: return@mapNotNull null
        lines = lines - figure.lines
        ImageBlock(PageImage(png, figure.box))
      }
    val borderless =
      BorderlessTableDetector.detect(lines).map { detected ->
        lines = lines -
          detected.rows
            .flatten()
            .flatten()
            .toSet()
        TableBlock(detected.box, borderlessTableOf(detected, compounds))
      }
    val images = page.images.filterNot { isBackground(it, page) }.map { ImageBlock(it) }
    return PageBlocks(page, lines, tables + borderless + figures + images)
  }

  /** Full page backgrounds and scans under an OCR text layer would only duplicate the text. */
  private fun isBackground(
    image: PageImage,
    page: PageContent,
  ): Boolean {
    val area = image.box.width * (image.box.bottom - image.box.top)
    if (area < 0.3f * page.width * page.height) return false
    return page.glyphs.count { !it.isSpace && image.box.contains(it.box.centerX, it.box.centerY) } > 20
  }

  private fun borderlessTableOf(
    detected: BorderlessTableDetector.Detected,
    compounds: Set<String>,
  ): Table {
    val rows =
      detected.rows.map { row ->
        row.map { cellLines ->
          val paragraphs = paragraphsOf(cellLines.sortedWith(compareBy({ it.baseline }, { it.box.left })), compounds)
          TableCell(paragraphs.filterIsInstance<Paragraph>(), 1, VerticalMerge.NONE)
        }
      }
    return Table(rows, detected.columnWidths)
  }

  private fun tableOf(
    detected: TableDetector.DetectedTable,
    glyphs: List<Glyph>,
    compounds: Set<String>,
  ): Pair<Table, Set<Glyph>>? {
    val used = mutableSetOf<Glyph>()
    val cells =
      detected.cells.map { cell ->
        if (cell.verticalMerge == VerticalMerge.CONTINUE) return@map cell to emptyList()
        val cellGlyphs = glyphs.filter { it !in used && cell.area.contains(it.box.centerX, it.box.centerY) }
        used += cellGlyphs
        val lines = TextLines.build(cellGlyphs).sortedWith(compareBy({ it.baseline }, { it.box.left }))
        cell to paragraphsOf(lines, compounds).filterIsInstance<Paragraph>()
      }
    val rows =
      cells
        .groupBy { it.first.row }
        .toSortedMap()
        .values
        .map { row -> row.map { (cell, paragraphs) -> TableCell(paragraphs, cell.colSpan, cell.verticalMerge) } }
    // Boxes and arrows of vector diagrams also form grids, but most of their "cells" stay empty.
    val textCells = cells.filter { it.first.verticalMerge != VerticalMerge.CONTINUE }
    val filled = textCells.count { it.second.isNotEmpty() }
    if (filled < 2 || textCells.size - filled >= MAX_EMPTY_CELL_RATIO * textCells.size) return null
    val widths = detected.xs.zipWithNext { a, b -> b - a }
    return Table(rows, widths) to used
  }

  private fun removePageNumbers(blocks: PageBlocks) {
    val sorted = blocks.lines.sortedBy { it.box.top }
    val zone = blocks.page.height * HEADER_FOOTER_ZONE
    val edges =
      listOfNotNull(
        sorted.firstOrNull()?.takeIf { it.box.bottom < zone },
        sorted.lastOrNull()?.takeIf { it.box.top > blocks.page.height - zone },
      )
    blocks.lines = blocks.lines.filterNot { it in edges && PAGE_NUMBER.matches(it.text.trim()) }
  }

  /**
   * Lines in the top or bottom tenth of the page repeating on at least half of the pages (numbers ignored).
   * The first repeated one without numbers becomes the Word header or footer, the others (page numbers) are dropped.
   */
  private fun removeRepeatedHeadersAndFooters(pages: List<PageBlocks>): Pair<String?, String?> {
    if (pages.size < 3) return null to null

    fun key(line: TextLine) = line.text.trim().replace(DIGITS, "#")

    fun inTop(
      line: TextLine,
      blocks: PageBlocks,
    ) = line.box.bottom < blocks.page.height * HEADER_FOOTER_ZONE

    fun inBottom(
      line: TextLine,
      blocks: PageBlocks,
    ) = line.box.top > blocks.page.height * (1 - HEADER_FOOTER_ZONE)

    val marginLines =
      pages.flatMap { blocks ->
        blocks.lines.filter { inTop(it, blocks) || inBottom(it, blocks) }.map { blocks to it }
      }
    val pageCountByKey =
      marginLines
        .groupBy { key(it.second) }
        .mapValues { (_, occurrences) -> occurrences.map { it.first }.distinct().size }
    val repeatedKeys = pageCountByKey.filterValues { it >= max(3, pages.size / 2) }.keys
    val repeated = marginLines.filter { key(it.second) in repeatedKeys }

    fun textOf(filter: (Pair<PageBlocks, TextLine>) -> Boolean) =
      repeated
        .firstOrNull { filter(it) && '#' !in key(it.second) }
        ?.second
        ?.text
        ?.trim()

    val header = textOf { inTop(it.second, it.first) }
    val footer = textOf { inBottom(it.second, it.first) }
    val removed = repeated.map { it.second }.toSet()
    pages.forEach { blocks -> blocks.lines = blocks.lines.filterNot { it in removed } }
    return header to footer
  }

  /**
   * Recursive XY cut: split at the widest vertical gutter if one runs through the whole region, otherwise
   * cut into horizontal bands and regroup consecutive bands that share a gutter (the body of a two column
   * page under a full width title), then recurse into each group.
   */
  private fun readingOrder(
    blocks: List<Block>,
    minGutter: Float,
  ): List<Block> {
    if (blocks.size <= 1) return blocks
    val gutter = Coverage.of(blocks).widestGap(minGutter)
    if (gutter != null) {
      val (left, right) = blocks.partition { it.box.right <= gutter }
      return readingOrder(left, minGutter) + readingOrder(right, minGutter)
    }
    val groups = groupBands(bands(blocks), minGutter)
    if (groups.size <= 1) return blocks.sortedWith(compareBy({ it.box.top }, { it.box.left }))
    return groups.flatMap { readingOrder(it, minGutter) }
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

  private fun paragraphsOf(
    ordered: List<Block>,
    compounds: Set<String>,
  ): MutableList<DocItem> {
    val items = mutableListOf<DocItem>()
    var current: ParagraphBuilder? = null
    for (block in ordered) {
      if (block is TextLine) {
        val builder = current
        if (builder != null && builder.accepts(block)) {
          builder.add(block)
          continue
        }
        builder?.let { items.addParagraph(it) }
        current = ParagraphBuilder(block, compounds)
        continue
      }
      current?.let { items.addParagraph(it) }
      current = null
      when (block) {
        is TableBlock -> items += block.table
        is ImageBlock -> items += Image(block.image.png, block.box.width, block.box.bottom - block.box.top)
        is TextLine -> Unit
      }
    }
    current?.let { items.addParagraph(it) }
    return items
  }

  private fun MutableList<DocItem>.addParagraph(builder: ParagraphBuilder) {
    val paragraph = builder.build()
    if (paragraph.runs.isNotEmpty()) this += paragraph
  }

  private class ParagraphBuilder(
    first: TextLine,
    private val compounds: Set<String>,
  ) {
    val lines = mutableListOf(first)
    private val markerAndLength = TextLines.listMarker(first.text, first.box.left)
    private val marker = markerAndLength?.first
    private val textLeft = textLeftOf(first)
    private var leading: Float? = null

    private fun textLeftOf(line: TextLine): Float {
      val markerChars = markerAndLength?.let { (_, length) -> line.text.take(length).count { !it.isWhitespace() } } ?: 0
      return line.glyphs
        .filterNot { it.isSpace }
        .getOrNull(markerChars)
        ?.box
        ?.left ?: line.box.left
    }

    fun accepts(next: TextLine): Boolean {
      val previous = lines.last()
      val size = max(previous.size, next.size)
      if (abs(previous.size - next.size) > 1f) return false
      val distance = next.baseline - previous.baseline
      if (abs(distance) <= 0.3f * size) return continuesOnSameLine(previous, next, size)
      if (distance < 0) return continuesInNextColumn(previous, next)
      if (distance > (leading?.let { it * 1.25f + 0.5f } ?: (1.6f * size))) return false
      if (next.box.left > previous.box.right || next.box.right < previous.box.left) return false
      if (TextLines.listMarker(next.text, next.box.left) != null) return false
      if (LEADER_SUFFIX.containsMatchIn(previous.text)) return false
      if (previous.allBold != next.allBold) return false
      if (endsShort(previous, next, size)) return false
      if (marker != null) return abs(next.box.left - textLeft) < size || abs(next.box.left - marker.markerLeft) < size
      return next.box.left <= previous.box.left + 0.8f * size
    }

    /** A sentence running from the bottom of one column to the top of the next. */
    private fun continuesInNextColumn(
      previous: TextLine,
      next: TextLine,
    ): Boolean {
      if (marker != null || previous.allBold != next.allBold || next.box.left < previous.box.left) return false
      if (previous.text
          .trimEnd()
          .lastOrNull()
          ?.let { it in TERMINAL_PUNCTUATION } != false
      ) {
        return false
      }
      return next.text.firstOrNull()?.isLowerCase() == true
    }

    /** A justified line with a very wide space was split into two pieces. */
    private fun continuesOnSameLine(
      previous: TextLine,
      next: TextLine,
      size: Float,
    ): Boolean {
      val gap = next.box.left - previous.box.right
      return gap > 0 && gap < 2.5f * size
    }

    /** A line that stops well before the column edge and ends a sentence closes the paragraph. */
    private fun endsShort(
      previous: TextLine,
      next: TextLine,
      size: Float,
    ): Boolean {
      val right = max(lines.maxOf { it.box.right }, next.box.right)
      val left = min(lines.minOf { it.box.left }, next.box.left)
      if (previous.box.right >= right - max(4f * size, 0.15f * (right - left))) return false
      return previous.text
        .trimEnd()
        .lastOrNull()
        ?.let { it in TERMINAL_PUNCTUATION } == true
    }

    fun add(next: TextLine) {
      val distance = next.baseline - lines.last().baseline
      if (leading == null && distance > 0.3f * next.size) leading = distance
      lines += next
    }

    fun build(): Paragraph {
      val runs = mutableListOf<Run>()
      lines.forEach { line ->
        val lineRuns = line.newRuns()
        runs.lastOrNull()?.let { joinLines(it, lineRuns.first(), compounds) }
        runs += lineRuns
      }
      markerAndLength?.let { (_, length) -> removePrefix(runs, length) }
      LEADER_SUFFIX.find(runs.joinToString("") { it.text })?.let { removeSuffix(runs, it.value.length) }
      return Paragraph(normalize(runs), lines.first().size, marker)
    }
  }

  private fun joinLines(
    last: Run,
    nextFirst: Run,
    compounds: Set<String>,
  ) {
    val trimmed = last.text.trimEnd()
    nextFirst.text = nextFirst.text.trimStart()
    if (trimmed.endsWith('\u00AD')) {
      last.text = trimmed.dropLast(1)
      return
    }
    val brokenWord =
      trimmed.length >= 2 &&
        trimmed.last() == '-' &&
        trimmed[trimmed.length - 2].isLetter() &&
        nextFirst.text.firstOrNull()?.isLetter() == true
    if (!brokenWord) {
      last.text = "$trimmed "
      return
    }
    val keepHyphen = nextFirst.text.first().isUpperCase() || isCompound(trimmed.dropLast(1), nextFirst.text, compounds)
    last.text = trimmed.takeIf { keepHyphen } ?: trimmed.dropLast(1)
  }

  /**
   * shortcut: without a dictionary, a compound broken at its hyphen is only recognized when the rest is itself
   * hyphenated ("proof-" + "of-work"), the word appears unbroken elsewhere in the document, or it starts with a
   * common compound prefix; add a hyphenation dictionary if pilot files still lose hyphens
   */
  private fun isCompound(
    before: String,
    after: String,
    compounds: Set<String>,
  ): Boolean {
    val head = before.takeLastWhile { it.isLetter() || it == '-' }
    val tail = after.takeWhile { it.isLetter() || it == '-' }
    if ('-' in tail) return true
    if (head.substringAfterLast('-').lowercase() in COMPOUND_PREFIXES) return true
    return "$head-$tail".lowercase() in compounds
  }

  private fun removeSuffix(
    runs: List<Run>,
    length: Int,
  ) {
    var remaining = length
    for (run in runs.asReversed()) {
      if (remaining == 0) return
      val cut = min(remaining, run.text.length)
      run.text = run.text.dropLast(cut)
      remaining -= cut
    }
  }

  private fun removePrefix(
    runs: List<Run>,
    length: Int,
  ) {
    var remaining = length
    for (run in runs) {
      if (remaining == 0) return
      val cut = min(remaining, run.text.length)
      run.text = run.text.substring(cut)
      remaining -= cut
    }
  }

  private fun normalize(runs: List<Run>): MutableList<Run> {
    val merged = mutableListOf<Run>()
    for (run in runs) {
      val last = merged.lastOrNull()
      if (last != null && last.style == run.style) {
        last.text += run.text
        continue
      }
      merged += run
    }
    merged.firstOrNull()?.let { it.text = it.text.trimStart() }
    merged.lastOrNull()?.let { it.text = it.text.trimEnd() }
    return merged.filter { it.text.isNotEmpty() }.toMutableList()
  }

  private fun assignHeadings(
    items: List<DocItem>,
    bodySize: Float,
  ) {
    items.filterIsInstance<Paragraph>().forEach { paragraph ->
      val text = paragraph.text
      if (text.length > 200 || text.count { it.isLetter() } < 2) return@forEach
      val ratio = paragraph.size / bodySize
      val boldLabel =
        ratio >= 0.95f &&
          text.length <= 80 &&
          paragraph.runs.all { it.style.bold } &&
          text.last() !in ".,;:"
      paragraph.heading =
        when {
          ratio >= 1.6f -> 1
          ratio >= 1.2f -> 2
          boldLabel -> 3
          else -> null
        }
    }
  }

  private fun assignListLevels(items: List<DocItem>) {
    val runs = mutableListOf<MutableList<Paragraph>>()
    var previousWasList = false
    items.forEach { item ->
      val listItem = (item as? Paragraph)?.takeIf { it.list != null }
      if (listItem != null && previousWasList) runs.last() += listItem
      if (listItem != null && !previousWasList) runs += mutableListOf(listItem)
      previousWasList = listItem != null
    }
    runs.forEach { run ->
      val minLeft = run.minOf { it.list!!.markerLeft }
      run.forEach { paragraph ->
        val list = paragraph.list!!
        list.level = ((list.markerLeft - minLeft) / (2 * paragraph.size)).roundToInt().coerceIn(0, 2)
      }
    }
  }

  /** A paragraph cut by a page break is joined back, so it stays one translation key. */
  private fun joinPages(
    pages: List<List<DocItem>>,
    compounds: Set<String>,
  ): List<DocItem> {
    val items = mutableListOf<DocItem>()
    pages.filter { it.isNotEmpty() }.forEach { page ->
      val first = page.first()
      val previous = items.lastOrNull()
      if (previous is Paragraph && first is Paragraph && continuesOnNextPage(previous, first)) {
        joinLines(previous.runs.last(), first.runs.first(), compounds)
        previous.runs += first.runs
        items += page.drop(1)
        return@forEach
      }
      if (items.isNotEmpty()) first.pageBreakBefore = true
      items += page
    }
    return items
  }

  private fun continuesOnNextPage(
    previous: Paragraph,
    next: Paragraph,
  ): Boolean {
    if (previous.list != null || previous.heading != null || next.list != null || next.heading != null) return false
    if (abs(previous.size - next.size) > 1f) return false
    if (previous.text
        .trimEnd()
        .lastOrNull()
        ?.let { it in TERMINAL_PUNCTUATION } != false
    ) {
      return false
    }
    return next.text.firstOrNull()?.isLowerCase() == true
  }

  private fun margins(pages: List<PageBlocks>): List<Float> {
    val boxes =
      pages.mapNotNull { blocks ->
        (blocks.lines + blocks.others).map { it.box }.reduceOrNull(Box::union)?.let { blocks.page to it }
      }

    fun clamp(value: Float?) = (value ?: 72f).coerceIn(18f, 108f)
    return listOf(
      clamp(boxes.minOfOrNull { it.second.left }),
      clamp(boxes.minOfOrNull { it.second.top }),
      clamp(boxes.minOfOrNull { (page, box) -> page.width - box.right }),
      clamp(boxes.minOfOrNull { (page, box) -> page.height - box.bottom }),
    )
  }
}
