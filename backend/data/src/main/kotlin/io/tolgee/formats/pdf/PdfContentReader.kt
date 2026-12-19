package io.tolgee.formats.pdf

import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorN
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingColorSpace
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceCMYKColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceGrayColor
import org.apache.pdfbox.contentstream.operator.color.SetNonStrokingDeviceRGBColor
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.graphics.image.PDImage
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.awt.geom.Point2D
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object PdfContentReader {
  const val MAX_GLYPHS_PER_PAGE = 100_000
  const val MAX_SEGMENTS_PER_PAGE = 5_000
  const val MAX_DRAWINGS_PER_PAGE = 5_000
  const val MAX_IMAGES_PER_PAGE = 50
  const val MAX_IMAGE_PIXELS = 16_000_000L

  fun read(document: PDDocument): List<PageContent> {
    val text = GlyphCollector().also { it.getText(document) }
    return document.pages.mapIndexed { index, page ->
      checkInterrupted()
      val graphics = GraphicsCollector(page)
      // shortcut: drawings and images on rotated pages are skipped, handle /Rotate when real files need it
      if (page.rotation == 0) graphics.processPage(page)
      PageContent(
        index = index,
        width = page.cropBox.width,
        height = page.cropBox.height,
        glyphs = text.glyphs[index + 1].orEmpty(),
        unmappedGlyphCount = text.unmapped[index + 1] ?: 0,
        segments = graphics.segments,
        drawings = graphics.drawings,
        images = graphics.images,
      )
    }
  }

  fun checkInterrupted() {
    if (Thread.interrupted()) throw InterruptedException("PDF conversion interrupted")
  }

  private class GlyphCollector : PDFTextStripper() {
    val glyphs = mutableMapOf<Int, MutableList<Glyph>>()
    val unmapped = mutableMapOf<Int, Int>()

    init {
      addOperator(SetNonStrokingColorSpace(this))
      addOperator(SetNonStrokingColor(this))
      addOperator(SetNonStrokingColorN(this))
      addOperator(SetNonStrokingDeviceRGBColor(this))
      addOperator(SetNonStrokingDeviceGrayColor(this))
      addOperator(SetNonStrokingDeviceCMYKColor(this))
    }

    override fun processPage(page: PDPage) {
      checkInterrupted()
      super.processPage(page)
    }

    override fun processTextPosition(position: TextPosition) {
      val pageGlyphs = glyphs.getOrPut(currentPageNo) { mutableListOf() }
      if (pageGlyphs.size >= MAX_GLYPHS_PER_PAGE) {
        throw PdfConversionException(
          PdfConversionException.Reason.TOO_LARGE,
          "Page $currentPageNo has more than $MAX_GLYPHS_PER_PAGE characters",
        )
      }
      val code = position.characterCodes.firstOrNull()
      if (code != null && position.font.toUnicode(code) == null) {
        unmapped.merge(currentPageNo, 1, Int::plus)
      }
      val text = sanitize(position.unicode ?: return)
      if (text.isEmpty()) return
      val size = abs(position.yScale).takeIf { it > 0 } ?: position.fontSizeInPt
      val baseline = position.yDirAdj
      pageGlyphs +=
        Glyph(
          text = text,
          box =
            Box(
              position.xDirAdj,
              baseline - 0.8f * size,
              position.xDirAdj + position.widthDirAdj,
              baseline + 0.2f * size,
            ),
          baseline = baseline,
          size = size,
          style = styleOf(position, size),
          direction = position.dir,
        )
    }

    private fun styleOf(
      position: TextPosition,
      size: Float,
    ): RunStyle {
      val name =
        position.font.name
          .orEmpty()
          .substringAfter('+')
      val lower = name.lowercase()
      val descriptor = position.font.fontDescriptor
      val bold =
        BOLD_MARKERS.any { it in lower } ||
          descriptor?.isForceBold == true ||
          (descriptor?.fontWeight ?: 0f) >= 600f ||
          graphicsState.textState.renderingMode == RenderingMode.FILL_STROKE
      val italic = "italic" in lower || "oblique" in lower || descriptor?.isItalic == true
      return RunStyle(
        bold = bold,
        italic = italic,
        size = (size * 2).let { Math.round(it) / 2f },
        color = colorOf(),
        font = familyOf(name),
      )
    }

    private fun colorOf(): String? {
      val rgb = runCatching { graphicsState.nonStrokingColor.toRGB() }.getOrNull() ?: return null
      val color = rgb and 0xFFFFFF
      if (color == 0) return null
      return "%06X".format(color)
    }

    private fun familyOf(fontName: String): String? {
      val family =
        fontName
          .split('-', ',')
          .first()
          .removeSuffix("PSMT")
          .removeSuffix("MT")
          .replace(CAMEL_CASE_BOUNDARY, " ")
      return family.ifBlank { null }
    }

    private fun sanitize(text: String): String =
      text.filter { char ->
        (char >= ' ' || char == '\t') && !char.isSurrogate() && char != '\uFFFE' && char != '\uFFFF'
      }

    companion object {
      private val BOLD_MARKERS = listOf("bold", "black", "heavy", "semibold", "demi", "medi")
      private val CAMEL_CASE_BOUNDARY = Regex("(?<=[a-z])(?=[A-Z])")
    }
  }

  private class GraphicsCollector(
    page: PDPage,
  ) : PDFGraphicsStreamEngine(page) {
    private val cropBox = page.cropBox
    private val edges = mutableListOf<Pair<Point2D, Point2D>>()
    private val rectangles = mutableListOf<Box>()
    private val pathPoints = mutableListOf<Point2D>()
    private var subpathStart: Point2D? = null
    private var current: Point2D? = null
    val segments = mutableListOf<Segment>()
    val drawings = mutableListOf<Box>()
    val images = mutableListOf<PageImage>()

    override fun appendRectangle(
      p0: Point2D,
      p1: Point2D,
      p2: Point2D,
      p3: Point2D,
    ) {
      edges += listOf(p0 to p1, p1 to p2, p2 to p3, p3 to p0)
      rectangles += boxOf(listOf(p0, p1, p2, p3))
      pathPoints += listOf(p0, p1, p2, p3)
      subpathStart = p0
      current = p0
    }

    override fun moveTo(
      x: Float,
      y: Float,
    ) {
      current = Point2D.Float(x, y)
      subpathStart = current
      pathPoints += Point2D.Float(x, y)
    }

    override fun lineTo(
      x: Float,
      y: Float,
    ) {
      val point = Point2D.Float(x, y)
      current?.let { edges += it to point }
      current = point
      pathPoints += point
    }

    override fun curveTo(
      x1: Float,
      y1: Float,
      x2: Float,
      y2: Float,
      x3: Float,
      y3: Float,
    ) {
      current = Point2D.Float(x3, y3)
      pathPoints += listOf(Point2D.Float(x1, y1), Point2D.Float(x2, y2), Point2D.Float(x3, y3))
    }

    override fun getCurrentPoint(): Point2D? = current

    override fun closePath() {
      val start = subpathStart ?: return
      current?.let { edges += it to start }
      current = start
    }

    override fun endPath() = clearPath()

    override fun strokePath() {
      addDrawing()
      edges.forEach { (from, to) -> addSegment(from, to) }
      clearPath()
    }

    override fun fillPath(windingRule: Int) {
      addDrawing()
      // Table rules are often drawn as thin filled rectangles instead of stroked lines.
      rectangles.filter { min(it.width, it.bottom - it.top) <= 3f }.forEach { addThinRectangle(it) }
      clearPath()
    }

    override fun fillAndStrokePath(windingRule: Int) = strokePath()

    override fun clip(windingRule: Int) = Unit

    override fun shadingFill(shadingName: COSName?) = Unit

    override fun drawImage(image: PDImage) {
      if (images.size >= MAX_IMAGES_PER_PAGE) return
      val matrix = graphicsState.currentTransformationMatrix
      val corners = listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f).map { (u, v) -> matrix.transformPoint(u, v) }
      val box = boxOf(corners)
      if (box.width < 8f || box.bottom - box.top < 8f) return
      if (image.width.toLong() * image.height > MAX_IMAGE_PIXELS) return
      val png =
        runCatching {
          ByteArrayOutputStream().also { ImageIO.write(image.image, "png", it) }.toByteArray()
        }.getOrNull() ?: return
      images += PageImage(png, box)
    }

    private fun addDrawing() {
      if (pathPoints.isEmpty() || drawings.size >= MAX_DRAWINGS_PER_PAGE) return
      drawings += boxOf(pathPoints)
    }

    private fun clearPath() {
      edges.clear()
      pathPoints.clear()
      rectangles.clear()
      subpathStart = null
      current = null
    }

    private fun addThinRectangle(box: Box) {
      if (box.width >= box.bottom - box.top) {
        addSegment(Segment(box.left, box.centerY, box.right, box.centerY))
        return
      }
      addSegment(Segment(box.centerX, box.top, box.centerX, box.bottom))
    }

    private fun addSegment(
      from: Point2D,
      to: Point2D,
    ) {
      val x1 = toPageX(from.x)
      val y1 = toPageY(from.y)
      val x2 = toPageX(to.x)
      val y2 = toPageY(to.y)
      if (abs(y1 - y2) < 1f) {
        val y = (y1 + y2) / 2
        addSegment(Segment(min(x1, x2), y, max(x1, x2), y))
        return
      }
      if (abs(x1 - x2) < 1f) {
        val x = (x1 + x2) / 2
        addSegment(Segment(x, min(y1, y2), x, max(y1, y2)))
      }
    }

    private fun addSegment(segment: Segment) {
      if (segments.size >= MAX_SEGMENTS_PER_PAGE) return
      if (segment.x2 - segment.x1 + segment.y2 - segment.y1 < 2f) return
      segments += segment
    }

    private fun boxOf(points: List<Point2D>): Box {
      val xs = points.map { toPageX(it.x) }
      val ys = points.map { toPageY(it.y) }
      return Box(xs.min(), ys.min(), xs.max(), ys.max())
    }

    private fun toPageX(x: Double) = (x - cropBox.lowerLeftX).toFloat()

    private fun toPageY(y: Double) = (cropBox.upperRightY - y).toFloat()
  }
}
