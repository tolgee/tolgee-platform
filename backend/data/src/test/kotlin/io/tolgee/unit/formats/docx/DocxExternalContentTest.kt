package io.tolgee.unit.formats.docx

import io.tolgee.formats.docx.DocxExternalContent
import io.tolgee.testing.assert
import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.TargetMode
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

class DocxExternalContentTest {
  @Test
  fun `removes external links and fields that load remote content, keeps hyperlinks and text`() {
    val original =
      XWPFDocument().use { doc ->
        doc.createParagraph().createRun().setText("Visible text")
        doc.createParagraph().apply {
          ctp.addNewFldSimple().apply {
            instr = " INCLUDEPICTURE \"http://169.254.169.254/latest\" "
            addNewR().addNewT().stringValue = "picture"
          }
        }
        doc.createParagraph().apply {
          createRun().ctr.addNewInstrText().stringValue = " INCLUDETEXT \"http://internal/secret\" "
        }
        doc.packagePart.addExternalRelationship(
          "http://internal/image.png",
          "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image",
        )
        doc.packagePart.addExternalRelationship(
          "https://tolgee.io",
          "http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink",
        )
        ByteArrayOutputStream().also { doc.write(it) }.toByteArray()
      }

    val cleaned = DocxExternalContent.remove(original)

    OPCPackage.open(cleaned.inputStream()).use { pkg ->
      val external =
        pkg.parts
          .filter { !it.isRelationshipPart }
          .flatMap { it.relationships }
          .filter { it.targetMode == TargetMode.EXTERNAL }
      external.map { it.targetURI.toString() }.assert.containsExactly("https://tolgee.io")
    }
    XWPFDocument(cleaned.inputStream()).use { doc ->
      val xml = doc.document.toString()
      xml.assert.doesNotContain("169.254.169.254")
      xml.assert.doesNotContain("internal/secret")
      doc.paragraphs[0]
        .text.assert
        .isEqualTo("Visible text")
    }
  }
}
