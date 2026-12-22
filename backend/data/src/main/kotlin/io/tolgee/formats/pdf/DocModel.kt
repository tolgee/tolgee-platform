package io.tolgee.formats.pdf

internal class DocModel(
  val pageWidth: Float,
  val pageHeight: Float,
  val margins: Margins,
  val items: List<DocItem>,
  val header: String?,
  val footer: String?,
)

/** In points. */
internal data class Margins(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
)

internal sealed interface DocItem {
  var pageBreakBefore: Boolean
}

internal class Run(
  var text: String,
  val style: RunStyle,
)

internal enum class ListFormat(
  val wordFormat: String,
) {
  BULLET("bullet"),
  DECIMAL("decimal"),
  LOWER_LETTER("lowerLetter"),
}

internal class ListMarker(
  val format: ListFormat,
  val start: Int,
  val markerLeft: Float,
  var level: Int = 0,
)

internal class Paragraph(
  val runs: MutableList<Run>,
  val size: Float,
  val list: ListMarker?,
  var heading: Int? = null,
  override var pageBreakBefore: Boolean = false,
) : DocItem {
  val text get() = runs.joinToString("") { it.text }
}

internal enum class VerticalMerge { NONE, START, CONTINUE }

internal class TableCell(
  val paragraphs: List<Paragraph>,
  val colSpan: Int,
  val verticalMerge: VerticalMerge,
)

internal class Table(
  val rows: List<List<TableCell>>,
  val columnWidths: List<Float>,
  override var pageBreakBefore: Boolean = false,
) : DocItem

internal class Image(
  val png: ByteArray,
  val width: Float,
  val height: Float,
  override var pageBreakBefore: Boolean = false,
) : DocItem
