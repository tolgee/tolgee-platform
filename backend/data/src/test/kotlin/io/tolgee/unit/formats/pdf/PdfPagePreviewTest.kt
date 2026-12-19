package io.tolgee.unit.formats.pdf

import io.tolgee.formats.pdf.PdfPagePreview
import io.tolgee.testing.assert
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

class PdfPagePreviewTest {
  private val pdf =
    PDDocument().use { document ->
      listOf(listOf("Data Processing Agreement", "First paragraph text."), listOf("Second page text."))
        .forEach { lines ->
          val page = PDPage(PDRectangle.A4)
          document.addPage(page)
          PDPageContentStream(document, page).use { stream ->
            stream.beginText()
            stream.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 12f)
            stream.newLineAtOffset(72f, 700f)
            lines.forEach {
              stream.showText(it)
              stream.newLineAtOffset(0f, -20f)
            }
            stream.endText()
          }
        }
      ByteArrayOutputStream().also { document.save(it) }.toByteArray()
    }

  @Test
  fun `finds boxes of texts in reading order`() {
    val boxes =
      PdfPagePreview.findBoxes(
        pdf,
        listOf("Data  processing agreement", "Missing text", "First paragraph text.", "Second page text."),
      )

    boxes[1].assert.isNull()
    boxes[0]!!.page.assert.isEqualTo(0)
    boxes[2]!!.page.assert.isEqualTo(0)
    boxes[3]!!.page.assert.isEqualTo(1)
    assertThat(boxes[0]!!.x).isBetween(70f, 74f)
    assertThat(boxes[2]!!.y).isGreaterThan(boxes[0]!!.y)
  }

  @Test
  fun `renders pages`() {
    PdfPagePreview
      .pages(pdf)
      .map { it.index }
      .assert
      .containsExactly(0, 1)
    PdfPagePreview
      .renderPng(pdf, 1, 72f)!!
      .size.assert
      .isGreaterThan(0)
    PdfPagePreview.renderPng(pdf, 2, 72f).assert.isNull()
  }

  @Test
  fun `caps the pixel size of huge pages`() {
    val huge =
      PDDocument().use { document ->
        document.addPage(PDPage(PDRectangle(14_400f, 14_400f)))
        ByteArrayOutputStream().also { document.save(it) }.toByteArray()
      }
    val image = ImageIO.read(PdfPagePreview.renderPng(huge, 0, 150f)!!.inputStream())
    image.width.assert.isLessThanOrEqualTo(3_500)
  }
}
