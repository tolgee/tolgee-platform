package io.tolgee.formats.pdf

import kotlin.math.max
import kotlin.math.min

/** Page coordinates in points, origin at the top left corner of the crop box, y growing down. */
internal data class Box(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  val width get() = right - left
  val centerX get() = (left + right) / 2
  val centerY get() = (top + bottom) / 2

  fun contains(
    x: Float,
    y: Float,
  ) = x >= left && x <= right && y >= top && y <= bottom

  fun union(other: Box) =
    Box(min(left, other.left), min(top, other.top), max(right, other.right), max(bottom, other.bottom))
}

internal data class RunStyle(
  val bold: Boolean,
  val italic: Boolean,
  val size: Float,
  val color: String?,
  val font: String?,
)

internal class Glyph(
  val text: String,
  val box: Box,
  val baseline: Float,
  val size: Float,
  val style: RunStyle,
  /** Text direction in degrees, 0 for upright text on an unrotated page. */
  val direction: Float = 0f,
) {
  val isSpace get() = text.isBlank()
}

/** Axis aligned: [y1] == [y2] for horizontal, [x1] == [x2] for vertical, with x1 <= x2 and y1 <= y2. */
internal data class Segment(
  val x1: Float,
  val y1: Float,
  val x2: Float,
  val y2: Float,
) {
  val isHorizontal get() = y1 == y2
}

internal class PageImage(
  val png: ByteArray,
  val box: Box,
)

internal class PageContent(
  val index: Int,
  val width: Float,
  val height: Float,
  val glyphs: List<Glyph>,
  val unmappedGlyphCount: Int,
  val segments: List<Segment>,
  /** Bounding boxes of painted vector paths. */
  val drawings: List<Box>,
  val images: List<PageImage>,
)
