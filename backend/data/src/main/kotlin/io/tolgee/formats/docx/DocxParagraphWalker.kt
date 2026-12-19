package io.tolgee.formats.docx

import org.apache.poi.xwpf.usermodel.IBody
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable

/**
 * The single paragraph order shared by segmenting and rebuilding: a segment's position is its index in [segments].
 */
object DocxParagraphWalker {
  private val HEADING = Regex("""heading\s*(\d)""", RegexOption.IGNORE_CASE)

  class WalkedParagraph(
    val paragraph: XWPFParagraph,
    val blockType: String,
    val content: DocxParagraphContent,
  )

  // shortcut: content controls (w:sdt blocks) and text boxes are not walked, add them when real documents need them
  fun paragraphs(doc: XWPFDocument): Sequence<Pair<XWPFParagraph, String>> =
    sequence {
      yieldAll(bodyParagraphs(doc, null))
      doc.headerList.forEach { yieldAll(bodyParagraphs(it, "header")) }
      doc.footerList.forEach { yieldAll(bodyParagraphs(it, "footer")) }
      doc.footnotes.forEach { yieldAll(bodyParagraphs(it, "footnote")) }
      doc.endnotes.forEach { yieldAll(bodyParagraphs(it, "footnote")) }
    }

  fun segments(doc: XWPFDocument): List<WalkedParagraph> =
    paragraphs(doc)
      .map { (paragraph, blockType) -> WalkedParagraph(paragraph, blockType, DocxParagraphContent.parse(paragraph)) }
      .filter { it.content.hasText }
      .toList()

  private fun bodyParagraphs(
    body: IBody,
    fixedBlockType: String?,
  ): Sequence<Pair<XWPFParagraph, String>> =
    sequence {
      body.bodyElements.forEach { element ->
        when (element) {
          is XWPFParagraph -> yield(element to (fixedBlockType ?: blockType(element)))
          is XWPFTable ->
            element.rows.forEach { row ->
              row.tableCells.forEach { cell -> yieldAll(bodyParagraphs(cell, fixedBlockType ?: "table_cell")) }
            }
        }
      }
    }

  private fun blockType(paragraph: XWPFParagraph): String {
    val styleId = paragraph.style
    val styleName =
      styleId?.let {
        paragraph.document.styles
          ?.getStyle(it)
          ?.name
      }
    val level = listOfNotNull(styleId, styleName).firstNotNullOfOrNull { HEADING.find(it)?.groupValues?.get(1) }
    if (level != null) return "heading$level"
    if (paragraph.numID != null) return "list_item"
    return "paragraph"
  }
}
