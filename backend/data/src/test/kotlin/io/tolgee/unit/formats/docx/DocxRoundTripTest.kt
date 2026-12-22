package io.tolgee.unit.formats.docx

import io.tolgee.formats.docx.DocxRebuilder
import io.tolgee.formats.docx.DocxSegmenter
import io.tolgee.testing.assert
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.junit.jupiter.api.Test
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STFldCharType
import java.io.ByteArrayOutputStream
import java.math.BigInteger

class DocxRoundTripTest {
  @Test
  fun `segments headings paragraphs list items and table cells in order`() {
    val file =
      docx {
        paragraph("Data Processing Agreement", style = "Heading1")
        paragraph("This agreement is made between the parties.")
        paragraph("First item").numID = BigInteger.ONE
        paragraph("Second item").numID = BigInteger.ONE
        paragraph("   ")
        val table = createTable(2, 2)
        (0..1).forEach { row ->
          (0..1).forEach { col ->
            table
              .getRow(row)
              .getCell(col)
              .paragraphs[0]
              .createRun()
              .setText("cell $row$col")
          }
        }
      }

    val segments = DocxSegmenter.segment(file.inputStream())

    segments.map { it.blockType }.assert.containsExactly(
      "heading1",
      "paragraph",
      "list_item",
      "list_item",
      "table_cell",
      "table_cell",
      "table_cell",
      "table_cell",
    )
    segments.map { it.position }.assert.containsExactly(0, 1, 2, 3, 4, 5, 6, 7)
    segments.map { it.text }.assert.contains("Data Processing Agreement", "cell 00", "cell 11")
  }

  @Test
  fun `bold span becomes b1 tag`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().setText("Data in the ")
          createRun().apply {
            isBold = true
            setText("European ")
          }
          createRun().apply {
            isBold = true
            setText("Union")
          }
          createRun().setText(".")
        }
      }

    val segment = DocxSegmenter.segment(file.inputStream()).single()

    segment.text.assert.isEqualTo("Data in the <b1>European Union</b1>.")
    segment.inlineCodes.assert.isEqualTo(mapOf("b1" to "bold"))
  }

  @Test
  fun `tab and footnote reference become locked placeholders`() {
    val file =
      docx {
        val footnote = createFootnote()
        footnote.createParagraph().createRun().setText("Footnote text")
        createParagraph().apply {
          createRun().apply {
            setText("Before")
            addTab()
            setText("after")
          }
          addFootnoteReference(footnote)
          createRun().setText(" page ")
          field(" PAGE ", "1")
        }
      }

    val segments = DocxSegmenter.segment(file.inputStream())
    val paragraph = segments.first()
    paragraph.text.assert.isEqualTo("Before{c1}after{c2} page {c3}")
    paragraph.inlineCodes.assert.isEqualTo(mapOf("c1" to "tab", "c2" to "footnote", "c3" to "field"))
    segments.map { it.blockType }.assert.containsExactly("paragraph", "footnote")
    val footnoteTranslation = segments[1].text.replace("Footnote text", "Poznámka")

    val rebuilt =
      DocxRebuilder.rebuild(
        file.inputStream(),
        mapOf(0 to "Předtím{c1}potom{c2} strana {c3}", 1 to footnoteTranslation),
      )

    val rebuiltSegments = DocxSegmenter.segment(rebuilt.inputStream())
    rebuiltSegments.map { it.text }.assert.containsExactly("Předtím{c1}potom{c2} strana {c3}", footnoteTranslation)
    val xml =
      XWPFDocument(rebuilt.inputStream()).use {
        it.paragraphs
          .first()
          .ctp
          .xmlText()
      }
    xml.assert.contains("w:tab", "w:footnoteReference", "w:instrText", "PAGE")
  }

  @Test
  fun `ICU special characters round trip`() {
    val file = docx { paragraph("Use {name} and don't") }

    val segment = DocxSegmenter.segment(file.inputStream()).single()
    segment.text.assert.isEqualTo("Use '{'name'}' and don't")

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to segment.text))
    XWPFDocument(rebuilt.inputStream()).use { it.paragraphs.single().text }.assert.isEqualTo("Use {name} and don't")
  }

  @Test
  fun `rebuild applies translations and keeps paragraph style`() {
    val file =
      docx {
        paragraph("Data Processing Agreement", style = "Heading1")
        createParagraph().apply {
          createRun().setText("Data in the ")
          createRun().apply {
            isItalic = true
            setText("Union")
          }
          createRun().setText(" are protected by law.")
        }
        createTable(1, 1)
          .getRow(0)
          .getCell(0)
          .paragraphs[0]
          .createRun()
          .setText("Cell")
        createHeader(org.apache.poi.wp.usermodel.HeaderFooterType.DEFAULT)
          .createParagraph()
          .createRun()
          .setText("Header")
      }
    val segments = DocxSegmenter.segment(file.inputStream())
    val translations =
      mapOf(
        0 to "Smlouva o zpracování dat",
        1 to "Data v <i1>Unii</i1> jsou chráněna zákonem.",
        2 to "Buňka",
        3 to "Záhlaví",
      )
    segments.map { it.text }.assert.containsExactly(
      "Data Processing Agreement",
      "Data in the <i1>Union</i1> are protected by law.",
      "Cell",
      "Header",
    )

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), translations)

    val rebuiltSegments = DocxSegmenter.segment(rebuilt.inputStream())
    rebuiltSegments.map { it.text }.assert.containsExactly(*translations.values.toTypedArray())
    rebuiltSegments.map { it.blockType }.assert.isEqualTo(segments.map { it.blockType })
    XWPFDocument(rebuilt.inputStream()).use { it.paragraphs.first().style }.assert.isEqualTo("Heading1")
  }

  @Test
  fun `hyperlink becomes a tag and survives rebuild`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().setText("See ")
          createHyperlinkRun("https://tolgee.io").setText("our website")
          createRun().setText(" for details.")
        }
      }
    DocxSegmenter
      .segment(file.inputStream())
      .single()
      .text.assert
      .isEqualTo("See <a1>our website</a1> for details.")

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to "Viz <a1>náš web</a1>."))

    XWPFDocument(rebuilt.inputStream()).use { doc ->
      val paragraph = doc.paragraphs.single()
      paragraph.text.assert.isEqualTo("Viz náš web.")
      paragraph.ctp
        .xmlText()
        .assert
        .contains("w:hyperlink")
    }
  }

  @Test
  fun `untranslated positions keep source`() {
    val file =
      docx {
        paragraph("First")
        paragraph("Second")
      }

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(1 to "Druhý"))

    DocxSegmenter
      .segment(rebuilt.inputStream())
      .map { it.text }
      .assert
      .containsExactly("First", "Druhý")
  }

  @Test
  fun `missing closing tag keeps text`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().apply {
            isBold = true
            setText("European Union")
          }
          createRun().setText(" rules apply here.")
        }
      }
    DocxSegmenter
      .segment(file.inputStream())
      .single()
      .text.assert
      .isEqualTo("<b1>European Union</b1> rules apply here.")

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to "<b1>Evropská unie"))

    XWPFDocument(rebuilt.inputStream()).use { it.paragraphs.single().text }.assert.isEqualTo("Evropská unie")
  }

  @Test
  fun `dropped locked placeholder is kept at paragraph end`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().apply {
            setText("A")
            addTab()
            setText("B")
          }
        }
      }

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to "AB"))

    DocxSegmenter
      .segment(rebuilt.inputStream())
      .single()
      .text.assert
      .isEqualTo("AB{c1}")
  }

  @Test
  fun `markup not in the source paragraph is dropped on rebuild`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().setText("Compare a<b and {x} ")
          createRun().apply {
            isBold = true
            setText("Bold")
          }
          createRun().setText(" in <x1>.")
        }
      }
    DocxSegmenter
      .segment(file.inputStream())
      .single()
      .text.assert
      .isEqualTo("Compare a<b and '{'x'}' <b1>Bold</b1> in <x1>.")

    val rebuilt =
      DocxRebuilder.rebuild(
        file.inputStream(),
        mapOf(0 to "Porovnej a<b a '{'x'}' <b1>Tučně</b1> <t9>x</t9>{c7} v <x1>."),
      )

    XWPFDocument(rebuilt.inputStream()).use { doc ->
      val paragraph = doc.paragraphs.single()
      paragraph.text.assert.isEqualTo("Porovnej a<b a {x} Tučně x v <x1>.")
      paragraph.runs
        .filter { it.isBold }
        .joinToString("") { it.text() }
        .assert
        .isEqualTo("Tučně")
    }
  }

  @Test
  fun `tag names skip markup that is literal text of the paragraph`() {
    val file =
      docx {
        createParagraph().apply {
          createRun().setText("Write <b1> then ")
          createRun().apply {
            isBold = true
            setText("here")
          }
        }
      }
    DocxSegmenter
      .segment(file.inputStream())
      .single()
      .text.assert
      .isEqualTo("Write <b1> then <b2>here</b2>")

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to "Napiš <b1> pak <b2>sem</b2>"))

    XWPFDocument(rebuilt.inputStream()).use { doc ->
      val paragraph = doc.paragraphs.single()
      paragraph.text.assert.isEqualTo("Napiš <b1> pak sem")
      paragraph.runs
        .filter { it.isBold }
        .joinToString("") { it.text() }
        .assert
        .isEqualTo("sem")
    }
  }

  @Test
  fun `field inside a hyperlink stays inside it on rebuild`() {
    val file =
      docx {
        createParagraph().ctp.addNewHyperlink().apply {
          anchor = "_Toc1"
          addNewR().addNewT().stringValue = "Introduction"
          addNewR().addNewFldChar().fldCharType = STFldCharType.BEGIN
          addNewR().addNewInstrText().stringValue = " PAGEREF _Toc1 \\h "
          addNewR().addNewFldChar().fldCharType = STFldCharType.SEPARATE
          addNewR().addNewT().stringValue = "3"
          addNewR().addNewFldChar().fldCharType = STFldCharType.END
        }
      }
    DocxSegmenter
      .segment(file.inputStream())
      .single()
      .text.assert
      .isEqualTo("<a1>Introduction</a1>{c1}")

    val rebuilt = DocxRebuilder.rebuild(file.inputStream(), mapOf(0 to "<a1>Úvod</a1>{c1}"))

    XWPFDocument(rebuilt.inputStream()).use { doc ->
      val links =
        doc.paragraphs
          .single()
          .ctp.hyperlinkList
      links
        .joinToString("") { link -> link.rList.joinToString("") { it.xmlText() } }
        .assert
        .contains("Úvod", "PAGEREF", ">3<", "fldCharType=\"end\"")
    }
  }

  private fun docx(build: XWPFDocument.() -> Unit): ByteArray =
    XWPFDocument().use { doc ->
      doc.build()
      ByteArrayOutputStream().also { doc.write(it) }.toByteArray()
    }

  private fun XWPFDocument.paragraph(
    text: String,
    style: String? = null,
  ): XWPFParagraph =
    createParagraph().also { p ->
      style?.let { p.style = it }
      p.createRun().setText(text)
    }

  private fun XWPFParagraph.field(
    instruction: String,
    result: String,
  ) {
    createRun().ctr.addNewFldChar().fldCharType = STFldCharType.BEGIN
    createRun().ctr.addNewInstrText().stringValue = instruction
    createRun().ctr.addNewFldChar().fldCharType = STFldCharType.SEPARATE
    createRun().setText(result)
    createRun().ctr.addNewFldChar().fldCharType = STFldCharType.END
  }
}
