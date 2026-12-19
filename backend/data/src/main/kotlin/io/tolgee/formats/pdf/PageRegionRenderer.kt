package io.tolgee.formats.pdf

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.rendering.PDFRenderer
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.min
import kotlin.math.sqrt

/** Renders figure regions; keeps only the last rendered page, figures arrive page by page. */
internal class PageRegionRenderer(
  document: PDDocument,
) : PdfLayoutAnalyzer.RegionRenderer {
  private val renderer = PDFRenderer(document)
  private val pages = document.pages
  private var cached: Pair<Int, BufferedImage>? = null

  override fun render(
    pageIndex: Int,
    region: Box,
  ): ByteArray? {
    val page = pages[pageIndex]
    val scale = min(MAX_SCALE, sqrt(MAX_PAGE_PIXELS / (page.cropBox.width * page.cropBox.height)))
    val image =
      cached?.takeIf { it.first == pageIndex }?.second
        ?: runCatching { renderer.renderImage(pageIndex, scale) }.getOrNull()?.also { cached = pageIndex to it }
        ?: return null
    val left = (region.left * scale).toInt().coerceIn(0, image.width - 1)
    val top = (region.top * scale).toInt().coerceIn(0, image.height - 1)
    val right = (region.right * scale).toInt().coerceIn(left + 1, image.width)
    val bottom = (region.bottom * scale).toInt().coerceIn(top + 1, image.height)
    return runCatching {
      ByteArrayOutputStream()
        .also { ImageIO.write(image.getSubimage(left, top, right - left, bottom - top), "png", it) }
        .toByteArray()
    }.getOrNull()
  }

  companion object {
    private const val MAX_SCALE = 2f
    private const val MAX_PAGE_PIXELS = 12_000_000f
  }
}
