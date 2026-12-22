package io.tolgee.formats.pdf

import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.sqrt

/**
 * Page images and approximate text boxes of a rendered document, for the translation preview.
 * Coordinates are PDF points with the origin in the page's top left corner.
 */
object PdfPagePreview {
  private const val MATCH_PREFIX_LENGTH = 40
  private const val MAX_PAGE_PIXELS = 12_000_000f

  data class Page(
    val index: Int,
    val width: Float,
    val height: Float,
  )

  data class Box(
    val page: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
  )

  fun pages(pdf: ByteArray): List<Page> =
    Loader.loadPDF(pdf).use { document ->
      document.pages.mapIndexed { index, page -> Page(index, page.mediaBox.width, page.mediaBox.height) }
    }

  fun renderPng(
    pdf: ByteArray,
    pageIndex: Int,
    dpi: Float,
  ): ByteArray? =
    Loader.loadPDF(pdf).use { document ->
      if (pageIndex !in 0 until document.numberOfPages) return null
      val box = document.getPage(pageIndex).cropBox
      val scale = minOf(dpi / 72f, sqrt(MAX_PAGE_PIXELS / (box.width * box.height)))
      val image = PDFRenderer(document).renderImage(pageIndex, scale)
      ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
    }

  /**
   * Finds each text by its first normalized characters, searching forward in reading order, so repeated short
   * texts map to their own occurrence. Returns null for texts that are not found.
   */
  fun findBoxes(
    pdf: ByteArray,
    texts: List<String>,
  ): List<Box?> =
    Loader.loadPDF(pdf).use { document ->
      val flow = TextFlow().also { it.collect(document) }
      val text = flow.text
      var cursor = 0
      texts.map { segmentText ->
        val normalized = normalize(segmentText)
        if (normalized.isBlank()) return@map null
        val index = text.indexOf(normalized.take(MATCH_PREFIX_LENGTH), cursor)
        if (index < 0) return@map null
        cursor = index + 1
        flow.box(index, minOf(index + normalized.length, text.length))
      }
    }

  private fun normalize(text: String): String = text.lowercase().replace(Regex("\\s+"), " ").trim()

  private class TextFlow : PDFTextStripper() {
    private val builder = StringBuilder()
    private val positions = mutableListOf<Pair<Int, TextPosition>?>()
    val text: String get() = builder.toString()

    fun collect(document: PDDocument) {
      getText(document)
    }

    override fun writeString(
      text: String,
      textPositions: List<TextPosition>,
    ) {
      textPositions.forEach { position ->
        position.unicode.lowercase().forEach { char ->
          if (char.isWhitespace()) return@forEach appendSpace()
          builder.append(char)
          positions += (currentPageNo - 1) to position
        }
      }
    }

    override fun writeWordSeparator() = appendSpace()

    override fun writeLineSeparator() = appendSpace()

    private fun appendSpace() {
      if (builder.isEmpty() || builder.last() == ' ') return
      builder.append(' ')
      positions += null
    }

    fun box(
      start: Int,
      end: Int,
    ): Box? {
      val first = positions.subList(start, end).firstNotNullOfOrNull { it } ?: return null
      val onPage =
        positions
          .subList(start, end)
          .filterNotNull()
          .filter { it.first == first.first }
          .map { it.second }
      val left = onPage.minOf { it.xDirAdj }
      val right = onPage.maxOf { it.xDirAdj + it.widthDirAdj }
      val top = onPage.minOf { it.yDirAdj - it.heightDir }
      val bottom = onPage.maxOf { it.yDirAdj }
      return Box(first.first, left, top, right - left, bottom - top)
    }
  }
}
