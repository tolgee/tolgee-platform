package io.tolgee.formats.pdf

import org.apache.poi.util.Units
import org.apache.poi.wp.usermodel.HeaderFooterType
import org.apache.poi.xwpf.usermodel.Document
import org.apache.poi.xwpf.usermodel.XWPFAbstractNum
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFStyle
import org.openxmlformats.schemas.wordprocessingml.x2006.main.NumberingDocument
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STMerge
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STPageOrientation
import org.openxmlformats.schemas.wordprocessingml.x2006.main.StylesDocument
import java.io.ByteArrayOutputStream
import java.math.BigInteger

internal object DocxWriter {
  private const val W_NAMESPACE = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

  fun write(model: DocModel): ByteArray {
    XWPFDocument().use { document ->
      addHeadingStyles(document)
      val textWidth = model.pageWidth - model.margins.left - model.margins.right
      val lists = ListNumbering(document)
      model.items.forEach { item ->
        when (item) {
          is Paragraph -> writeParagraph(document.createParagraph(), item, lists)
          is Table -> writeTable(document, item, lists)
          is Image -> writeImage(document.createParagraph(), item, textWidth)
        }
        if (item !is Paragraph || item.list == null) lists.endRun()
      }
      writeSection(document, model)
      return ByteArrayOutputStream().also { document.write(it) }.toByteArray()
    }
  }

  private fun writeParagraph(
    target: XWPFParagraph,
    paragraph: Paragraph,
    lists: ListNumbering,
  ) {
    paragraph.heading?.let { target.style = "Heading$it" }
    target.isPageBreak = paragraph.pageBreakBefore
    target.spacingAfter = 120
    paragraph.list?.let { list ->
      target.numID = lists.numIdFor(paragraph)
      target.setNumILvl(BigInteger.valueOf(list.level.toLong()))
    }
    paragraph.runs.forEach { run ->
      target.createRun().apply {
        setText(run.text)
        isBold = run.style.bold
        isItalic = run.style.italic
        setFontSize(run.style.size.toDouble())
        run.style.color?.let { color = it }
        run.style.font?.let { fontFamily = it }
      }
    }
  }

  private fun writeTable(
    document: XWPFDocument,
    table: Table,
    lists: ListNumbering,
  ) {
    if (table.pageBreakBefore) document.createParagraph().isPageBreak = true
    val columnCount = table.columnWidths.size
    val target = document.createTable(table.rows.size, columnCount)
    val grid = target.ctTbl.tblGrid ?: target.ctTbl.addNewTblGrid()
    while (grid.sizeOfGridColArray() < columnCount) grid.addNewGridCol()
    table.columnWidths.forEachIndexed { index, width -> grid.getGridColArray(index).w = twips(width) }
    table.rows.forEachIndexed { rowIndex, cells ->
      val row = target.getRow(rowIndex)
      // Spanned cells replace several grid cells, drop the surplus ones from the end of the row.
      repeat(columnCount - cells.size) { row.removeCell(row.tableCells.lastIndex) }
      cells.forEachIndexed { cellIndex, cell ->
        val targetCell = row.getCell(cellIndex)
        val properties = targetCell.ctTc.tcPr ?: targetCell.ctTc.addNewTcPr()
        if (cell.colSpan > 1) properties.addNewGridSpan().`val` = BigInteger.valueOf(cell.colSpan.toLong())
        when (cell.verticalMerge) {
          VerticalMerge.START -> properties.addNewVMerge().`val` = STMerge.RESTART
          VerticalMerge.CONTINUE -> properties.addNewVMerge().`val` = STMerge.CONTINUE
          VerticalMerge.NONE -> Unit
        }
        cell.paragraphs.forEachIndexed { index, paragraph ->
          val target = targetCell.paragraphs.getOrNull(index) ?: targetCell.addParagraph()
          writeParagraph(target, paragraph, lists)
        }
      }
    }
  }

  private fun writeImage(
    target: XWPFParagraph,
    image: Image,
    textWidth: Float,
  ) {
    target.isPageBreak = image.pageBreakBefore
    val scale = minOf(1f, textWidth / image.width)
    target.createRun().addPicture(
      image.png.inputStream(),
      Document.PICTURE_TYPE_PNG,
      "image.png",
      Units.toEMU((image.width * scale).toDouble()),
      Units.toEMU((image.height * scale).toDouble()),
    )
  }

  private fun writeSection(
    document: XWPFDocument,
    model: DocModel,
  ) {
    val section = document.document.body.sectPr ?: document.document.body.addNewSectPr()
    // shortcut: one page size and margin set for the whole document, write a section per page size if mixed sizes matter
    section.addNewPgSz().apply {
      w = twips(model.pageWidth)
      h = twips(model.pageHeight)
      if (model.pageWidth > model.pageHeight) orient = STPageOrientation.LANDSCAPE
    }
    section.addNewPgMar().apply {
      left = twips(model.margins.left)
      top = twips(model.margins.top)
      right = twips(model.margins.right)
      bottom = twips(model.margins.bottom)
      header = BigInteger.valueOf(360)
      footer = BigInteger.valueOf(360)
    }
    model.header?.let {
      document
        .createHeader(HeaderFooterType.DEFAULT)
        .createParagraph()
        .createRun()
        .setText(it)
    }
    model.footer?.let {
      document
        .createFooter(HeaderFooterType.DEFAULT)
        .createParagraph()
        .createRun()
        .setText(it)
    }
  }

  private fun twips(points: Float) = BigInteger.valueOf(Math.round(points * 20.0))

  private fun addHeadingStyles(document: XWPFDocument) {
    val styles = document.createStyles()
    val xml =
      listOf(
        1 to 240,
        2 to 200,
        3 to 160,
      ).joinToString("", """<w:styles xmlns:w="$W_NAMESPACE">""", "</w:styles>") { (level, spaceBefore) ->
        """<w:style w:type="paragraph" w:styleId="Heading$level"><w:name w:val="heading $level"/>""" +
          """<w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/><w:pPr><w:keepNext/>""" +
          """<w:spacing w:before="$spaceBefore" w:after="120"/><w:outlineLvl w:val="${level - 1}"/></w:pPr>""" +
          """<w:rPr><w:b/></w:rPr></w:style>"""
      }
    StylesDocument.Factory
      .parse(xml)
      .styles.styleList
      .forEach { styles.addStyle(XWPFStyle(it, styles)) }
  }

  /** One Word list per run of consecutive list paragraphs, so numbering restarts where the PDF restarted it. */
  private class ListNumbering(
    private val document: XWPFDocument,
  ) {
    private val numbering by lazy { document.createNumbering() }
    private var lastParagraph: Paragraph? = null
    private var lastNumId: BigInteger? = null
    private var nextAbstractId = 0

    fun endRun() {
      lastParagraph = null
    }

    fun numIdFor(paragraph: Paragraph): BigInteger {
      val current = lastNumId
      val previous = lastParagraph
      lastParagraph = paragraph
      if (current != null && previous != null && isSameList(previous, paragraph)) return current
      return createList(paragraph).also { lastNumId = it }
    }

    private fun isSameList(
      previous: Paragraph,
      next: Paragraph,
    ): Boolean {
      val previousList = previous.list ?: return false
      val nextList = next.list ?: return false
      return nextList.level > 0 || previousList.level > 0 || previousList.format == nextList.format
    }

    private fun createList(first: Paragraph): BigInteger {
      val list = first.list!!
      // shortcut: levels other than the first item's are bullets, pre-scan the whole list if nested numbering shows up
      val levels =
        (0..2).joinToString("") { level ->
          val format = list.format.takeIf { level == list.level } ?: ListFormat.BULLET
          val start = list.start.takeIf { level == list.level } ?: 1
          val text = "\u2022".takeIf { format == ListFormat.BULLET } ?: "%${level + 1}."
          """<w:lvl w:ilvl="$level"><w:start w:val="$start"/><w:numFmt w:val="${format.wordFormat}"/>""" +
            """<w:lvlText w:val="$text"/><w:lvlJc w:val="left"/>""" +
            """<w:pPr><w:ind w:left="${720 * (level + 1)}" w:hanging="360"/></w:pPr></w:lvl>"""
        }
      val abstractId = nextAbstractId++
      val xml =
        """<w:numbering xmlns:w="$W_NAMESPACE"><w:abstractNum w:abstractNumId="$abstractId">""" +
          """<w:multiLevelType w:val="hybridMultilevel"/>$levels</w:abstractNum></w:numbering>"""
      val abstractNum =
        XWPFAbstractNum(
          NumberingDocument.Factory
            .parse(xml)
            .numbering
            .getAbstractNumArray(0),
          numbering,
        )
      return numbering.addNum(numbering.addAbstractNum(abstractNum))
    }
  }
}
