package io.tolgee.unit.formats.pdf

import io.tolgee.formats.pdf.PdfConversionException
import io.tolgee.formats.pdf.PdfToDocxConverter
import io.tolgee.testing.assert
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream

class PdfToDocxConverterTest {
  private val regular = PDType1Font(FontName.HELVETICA)
  private val bold = PDType1Font(FontName.HELVETICA_BOLD)
  private val italic = PDType1Font(FontName.HELVETICA_OBLIQUE)

  @Test
  fun `joins lines into paragraphs and reads two columns column by column`() {
    val docx =
      convert(
        page {
          text(50f, 60f, "Annual report", size = 24f)
          lines(50f, 120f, "Left one starts here and", "continues on this line.")
          lines(50f, 160f, "Left two is the second", "paragraph of the left side.")
          lines(320f, 120f, "Right one starts here and", "goes on in the right column.")
          lines(320f, 160f, "Right two closes the", "right column for good.")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "Annual report",
      "Left one starts here and continues on this line.",
      "Left two is the second paragraph of the left side.",
      "Right one starts here and goes on in the right column.",
      "Right two closes the right column for good.",
    )
  }

  @Test
  fun `infers headings from relative font size`() {
    val docx =
      convert(
        page {
          text(50f, 60f, "Big title", size = 24f)
          text(50f, 100f, "Smaller section", size = 14f)
          lines(50f, 130f, "Body text that is long enough to be", "the most common size in the document.")
          lines(50f, 170f, "Another body paragraph with more", "words so body size clearly wins.")
        },
      )

    val styles = docx.textParagraphs().associate { it.text to it.style }
    styles["Big title"].assert.isEqualTo("Heading1")
    styles["Smaller section"].assert.isEqualTo("Heading2")
    styles["Body text that is long enough to be the most common size in the document."].assert.isNull()
    docx.styles
      .styleExist("Heading1")
      .assert
      .isTrue()
  }

  @Test
  fun `keeps bold and italic runs inside one paragraph`() {
    val docx =
      convert(
        page {
          beginText()
          newLineAtOffset(50f, 842f - 100f)
          setFont(regular, 11f)
          showText("This is ")
          setFont(bold, 11f)
          showText("very important")
          setFont(regular, 11f)
          showText(" and ")
          setFont(italic, 11f)
          showText("stylish")
          setFont(regular, 11f)
          showText(" text.")
          endText()
        },
      )

    val paragraph = docx.textParagraphs().single()
    paragraph.text.assert.isEqualTo("This is very important and stylish text.")
    paragraph.runs
      .single { it.isBold }
      .text()
      .trim()
      .assert
      .isEqualTo("very important")
    paragraph.runs
      .single { it.isItalic }
      .text()
      .trim()
      .assert
      .isEqualTo("stylish")
    paragraph.runs
      .first()
      .fontSizeAsDouble.assert
      .isEqualTo(11.0)
  }

  @Test
  fun `detects bulleted and numbered lists`() {
    val docx =
      convert(
        page {
          text(50f, 100f, "Shopping list:")
          text(60f, 120f, "\u2022  Apples")
          text(60f, 135f, "\u2022  Pears")
          text(50f, 165f, "Steps:")
          text(60f, 185f, "1. Open the box")
          text(60f, 200f, "2. Close the box")
        },
      )

    val paragraphs = docx.textParagraphs()
    paragraphs.map { it.text }.assert.containsExactly(
      "Shopping list:",
      "Apples",
      "Pears",
      "Steps:",
      "Open the box",
      "Close the box",
    )
    val apples = paragraphs[1]
    val open = paragraphs[4]
    apples.numID.assert.isNotNull
    paragraphs[2].numID.assert.isEqualTo(apples.numID)
    apples.numFmt.assert.isEqualTo("bullet")
    open.numFmt.assert.isEqualTo("decimal")
    paragraphs[5].numID.assert.isEqualTo(open.numID)
  }

  @Test
  fun `keeps a number on the last line when it is not in the footer zone`() {
    val docx =
      convert(
        page {
          text(50f, 100f, "The company was founded in")
          text(50f, 115f, "2024")
        },
      )

    docx
      .textParagraphs()
      .joinToString(" ") { it.text }
      .assert
      .contains("2024")
  }

  @Test
  fun `starts a new word list after a paragraph between two lists`() {
    val docx =
      convert(
        page {
          text(60f, 100f, "1. Open the box")
          text(60f, 115f, "2. Close the box")
          text(50f, 145f, "Then wait a little while.")
          text(60f, 175f, "1. Open the lid")
          text(60f, 190f, "2. Close the lid")
        },
      )

    val paragraphs = docx.textParagraphs()
    paragraphs[3].text.assert.isEqualTo("Open the lid")
    paragraphs[3].numID.assert.isNotNull
    paragraphs[3].numID.assert.isNotEqualTo(paragraphs[0].numID)
  }

  @Test
  fun `writes a ruled table as a real word table`() {
    val docx =
      convert(
        page {
          text(50f, 60f, "Prices")
          // 2 rows x 3 columns, top at 100, rows 25pt high, columns 100pt wide
          for (y in listOf(100f, 125f, 150f)) hLine(50f, 350f, y)
          for (x in listOf(50f, 150f, 250f, 350f)) vLine(x, 100f, 150f)
          text(55f, 117f, "Item")
          text(155f, 117f, "Price")
          text(255f, 117f, "Note")
          text(55f, 142f, "Apple")
          text(155f, 142f, "10 EUR")
          text(255f, 142f, "Fresh")
          text(50f, 190f, "After the table.")
        },
      )

    val table = docx.tables.single()
    table.rows.map { row -> row.tableCells.map { it.text } }.assert.containsExactly(
      listOf("Item", "Price", "Note"),
      listOf("Apple", "10 EUR", "Fresh"),
    )
    docx
      .textParagraphs()
      .map { it.text }
      .assert
      .containsExactly("Prices", "After the table.")
    docx.bodyElements
      .indexOf(table)
      .assert
      .isEqualTo(1)
  }

  @Test
  fun `breaks pages and takes page size from the pdf`() {
    val docx =
      convert(
        page { text(50f, 100f, "First page text.") },
        page { text(50f, 100f, "Second page text.") },
        size = PDRectangle.LETTER,
      )

    val paragraphs = docx.textParagraphs()
    paragraphs.map { it.text }.assert.containsExactly("First page text.", "Second page text.")
    paragraphs[1].isPageBreak.assert.isTrue()
    val pageSize = docx.document.body.sectPr.pgSz
    pageSize.w
      .toString()
      .assert
      .isEqualTo((612 * 20).toString())
    pageSize.h
      .toString()
      .assert
      .isEqualTo((792 * 20).toString())
  }

  @Test
  fun `joins a sentence running from one column into the next`() {
    val docx =
      convert(
        page {
          lines(50f, 100f, "This sentence starts at the", "bottom of the left")
          lines(320f, 100f, "column and ends in the right one.", "It keeps going here.")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "This sentence starts at the bottom of the left column and ends in the right one. It keeps going here.",
    )
  }

  @Test
  fun `keeps wrapped lines of a list item in the item`() {
    val docx =
      convert(
        page {
          lines(50f, 100f, "1. Term. This agreement starts today", "and wraps back to the left margin.")
          text(50f, 124f, "2. Law. Czech law applies.")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "Term. This agreement starts today and wraps back to the left margin.",
      "Law. Czech law applies.",
    )
  }

  @Test
  fun `moves repeated headers to the word header and drops page numbers`() {
    val pages =
      (1..3).map { number ->
        page {
          text(50f, 30f, "ACME Confidential")
          text(50f, 100f, "Body of page $number.")
          text(280f, 820f, "Page $number")
        }
      }
    val docx = convert(*pages.toTypedArray())

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "Body of page 1.",
      "Body of page 2.",
      "Body of page 3.",
    )
    docx.headerList
      .single()
      .text
      .trim()
      .assert
      .isEqualTo("ACME Confidential")
  }

  @Test
  fun `turns aligned columns without rules into a word table`() {
    val docx =
      convert(
        page {
          text(50f, 100f, "Price list")
          listOf("Plan" to "Billing", "Basic" to "Monthly", "Business" to "Yearly", "Enterprise" to "Custom")
            .forEachIndexed { index, (plan, billing) ->
              val top = 130f + index * 15f
              text(50f, top, plan)
              text(200f, top, billing)
              text(350f, top, "EUR ${index * 10}")
            }
          text(50f, 220f, "Prices include VAT and are billed in advance.")
        },
      )

    val table = docx.tables.single()
    table.rows.map { row -> row.tableCells.map { it.text } }.assert.containsExactly(
      listOf("Plan", "Billing", "EUR 0"),
      listOf("Basic", "Monthly", "EUR 10"),
      listOf("Business", "Yearly", "EUR 20"),
      listOf("Enterprise", "Custom", "EUR 30"),
    )
    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "Price list",
      "Prices include VAT and are billed in advance.",
    )
  }

  @Test
  fun `keeps diagram labels inside a rendered figure`() {
    val docx =
      convert(
        page {
          lines(50f, 100f, "The diagram below shows how blocks", "are chained together by their hashes.")
          listOf(50f, 200f, 350f).forEach { x ->
            addRect(x, 842f - 220f, 100f, 60f)
            stroke()
          }
          hLine(150f, 200f, 190f)
          hLine(300f, 350f, 190f)
          text(60f, 185f, "Block")
          text(60f, 200f, "Hash")
          text(210f, 185f, "Block")
          text(210f, 200f, "Hash")
          text(360f, 185f, "Tx")
          lines(50f, 260f, "Each block refers to the previous one.")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "The diagram below shows how blocks are chained together by their hashes.",
      "Each block refers to the previous one.",
    )
    docx.allPictures.size.assert
      .isEqualTo(1)
  }

  @Test
  fun `keeps a formula together as a rendered image`() {
    val docx =
      convert(
        page {
          lines(50f, 100f, "The probability is computed as follows:")
          text(80f, 125f, "q")
          text(70f, 135f, "P = 1 +")
          text(80f, 145f, "p")
          lines(50f, 175f, "where p and q are the two probabilities.")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "The probability is computed as follows:",
      "where p and q are the two probabilities.",
    )
    docx.allPictures.size.assert
      .isEqualTo(1)
  }

  @Test
  fun `keeps the hyphen of compounds broken at the line end`() {
    val docx =
      convert(
        page {
          lines(
            50f,
            100f,
            "Our proof-",
            "of-work system builds on a well-",
            "known idea, so its transla-",
            "tion is simple. Mining is proof-",
            "of-work too.",
          )
        },
      )

    docx.textParagraphs().single().text.assert.isEqualTo(
      "Our proof-of-work system builds on a well-known idea, so its translation is simple. " +
        "Mining is proof-of-work too.",
    )
  }

  @Test
  fun `drops dot leaders and page numbers from table of contents entries`() {
    val docx =
      convert(
        page {
          text(50f, 100f, "Contents")
          text(50f, 130f, "Introduction .............................................. 3")
          text(50f, 150f, "Getting started ..........................................")
          text(400f, 150f, "12")
          text(50f, 170f, "Appendix . . . . . . . . . . . . . . . . . . . . . . . . . . iv")
        },
      )

    docx.textParagraphs().map { it.text }.assert.containsExactly(
      "Contents",
      "Introduction",
      "Getting started",
      "Appendix",
    )
    docx.tables.assert.isEmpty()
  }

  @Test
  fun `rejects a pdf without a text layer`() {
    val bytes =
      pdfBytes(
        page {
          val image = BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB)
          drawImage(LosslessFactory.createFromImage(it, image), 50f, 300f, 400f, 400f)
        },
      )

    assertThrows<PdfConversionException> { PdfToDocxConverter.convert(bytes.inputStream()) }
      .reason.assert
      .isEqualTo(PdfConversionException.Reason.NO_TEXT_LAYER)
  }

  @Test
  fun `rejects a password protected pdf`() {
    val bytes =
      pdfBytes(page { text(50f, 100f, "Secret.") }) {
        protect(StandardProtectionPolicy("owner", "user", AccessPermission()))
      }

    assertThrows<PdfConversionException> { PdfToDocxConverter.convert(bytes.inputStream()) }
      .reason.assert
      .isEqualTo(PdfConversionException.Reason.ENCRYPTED)
  }

  @Test
  fun `rejects input that is not a pdf`() {
    assertThrows<PdfConversionException> { PdfToDocxConverter.convert("hello".byteInputStream()) }
      .reason.assert
      .isEqualTo(PdfConversionException.Reason.INVALID_PDF)
  }

  private fun XWPFDocument.textParagraphs(): List<XWPFParagraph> = paragraphs.filter { it.text.isNotBlank() }

  private fun page(draw: PDPageContentStream.(PDDocument) -> Unit) = draw

  private fun convert(
    vararg pages: PDPageContentStream.(PDDocument) -> Unit,
    size: PDRectangle = PDRectangle.A4,
  ): XWPFDocument {
    val docx = PdfToDocxConverter.convert(pdfBytes(*pages, size = size).inputStream())
    return XWPFDocument(docx.inputStream())
  }

  private fun pdfBytes(
    vararg pages: PDPageContentStream.(PDDocument) -> Unit,
    size: PDRectangle = PDRectangle.A4,
    customize: PDDocument.() -> Unit = {},
  ): ByteArray {
    PDDocument().use { document ->
      pages.forEach { draw ->
        val page = PDPage(size)
        document.addPage(page)
        PDPageContentStream(document, page).use { it.draw(document) }
      }
      document.customize()
      return ByteArrayOutputStream().also { document.save(it) }.toByteArray()
    }
  }

  /** [top] is the baseline measured from the top of an A4 page. */
  private fun PDPageContentStream.text(
    x: Float,
    top: Float,
    text: String,
    size: Float = 10f,
  ) {
    beginText()
    setFont(regular, size)
    newLineAtOffset(x, 842f - top)
    showText(text)
    endText()
  }

  private fun PDPageContentStream.lines(
    x: Float,
    top: Float,
    vararg lines: String,
  ) {
    lines.forEachIndexed { index, line -> text(x, top + index * 12f, line) }
  }

  private fun PDPageContentStream.hLine(
    x1: Float,
    x2: Float,
    top: Float,
  ) {
    moveTo(x1, 842f - top)
    lineTo(x2, 842f - top)
    stroke()
  }

  private fun PDPageContentStream.vLine(
    x: Float,
    top1: Float,
    top2: Float,
  ) {
    moveTo(x, 842f - top1)
    lineTo(x, 842f - top2)
    stroke()
  }
}
