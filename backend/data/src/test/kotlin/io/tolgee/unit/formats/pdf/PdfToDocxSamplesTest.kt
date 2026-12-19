package io.tolgee.unit.formats.pdf

import io.tolgee.formats.pdf.PdfToDocxConverter
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFTable
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.io.File

/**
 * Manual quality harness: converts every PDF in $PDF_SAMPLES_DIR into `out/<name>.docx` plus a readable
 * `out/<name>.txt` outline (styles, list markers, tables) to inspect without Word.
 */
@EnabledIfEnvironmentVariable(named = "PDF_SAMPLES_DIR", matches = ".+")
class PdfToDocxSamplesTest {
  @Test
  fun `converts sample pdfs`() {
    val directory = File(System.getenv("PDF_SAMPLES_DIR"))
    val out = File(directory, "out").apply { mkdirs() }
    directory.listFiles { file -> file.extension.lowercase() == "pdf" }!!.sorted().forEach { pdf ->
      val started = System.currentTimeMillis()
      val docx =
        runCatching { PdfToDocxConverter.convert(pdf.inputStream()) }.getOrElse {
          println("${pdf.name}: FAILED ${it.message}")
          return@forEach
        }
      File(out, "${pdf.nameWithoutExtension}.docx").writeBytes(docx)
      val document = XWPFDocument(docx.inputStream())
      val outline = outline(document)
      File(out, "${pdf.nameWithoutExtension}.txt").writeText(outline.joinToString("\n"))
      val paragraphs = document.paragraphs.count { it.text.isNotBlank() }
      val headings = outline.count { it.startsWith("[H") }
      val listItems = outline.count { it.startsWith("[LIST") }
      println(
        "${pdf.name}: ${System.currentTimeMillis() - started} ms, $paragraphs paragraphs, $headings headings, " +
          "$listItems list items, ${document.tables.size} tables, ${document.allPictures.size} images",
      )
    }
  }

  private fun outline(document: XWPFDocument): List<String> =
    document.bodyElements.flatMap { element ->
      when (element) {
        is XWPFParagraph -> listOfNotNull(describe(element))
        is XWPFTable ->
          listOf("[TABLE ${element.rows.size} rows]") +
            element.rows.map { row -> "  | " + row.tableCells.joinToString(" | ") { it.text.replace("\n", " / ") } }
        else -> emptyList()
      }
    }

  private fun describe(paragraph: XWPFParagraph): String? {
    val breakMark = "[PAGE] ".takeIf { paragraph.isPageBreak }.orEmpty()
    if (paragraph.runs.any { it.embeddedPictures.isNotEmpty() }) return "$breakMark[IMAGE]"
    if (paragraph.text.isBlank()) return breakMark.ifEmpty { null }
    paragraph.style?.let { return "$breakMark[${it.replace("Heading", "H")}] ${paragraph.text}" }
    paragraph.numFmt?.let { return "$breakMark[LIST $it ${paragraph.numIlvl}] ${paragraph.text}" }
    return "$breakMark[P] ${paragraph.text}"
  }
}
