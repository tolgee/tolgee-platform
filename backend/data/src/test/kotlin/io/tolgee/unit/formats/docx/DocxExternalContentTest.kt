package io.tolgee.unit.formats.docx

import io.tolgee.formats.docx.DocxExternalContent
import io.tolgee.testing.assert
import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.TargetMode
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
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

  @ParameterizedTest
  @ValueSource(
    strings = [
      // field name split over two runs
      """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText>INCLUDE</w:instrText></w:r>""" +
        """<w:r><w:instrText>TEXT "http://169.254.169.254/x"</w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="separate"/></w:r><w:r><w:t>result</w:t></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
      // lowercase name
      """<w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:instrText> includepicture "http://169.254.169.254/x" </w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
      // name written with a character reference
      """<w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:instrText>&#73;NCLUDETEXT "http://169.254.169.254/x"</w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
      // simple field, lowercase
      """<w:fldSimple w:instr=" link Excel.Sheet.8 &quot;http://169.254.169.254/x&quot; "><w:r><w:t>r</w:t></w:r></w:fldSimple>""",
      // quoted field name
      """<w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:instrText>"INCLUDEPICTURE" "http://169.254.169.254/x"</w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
      // quoted field name in a simple field
      """<w:fldSimple w:instr=" &quot;INCLUDETEXT&quot; &quot;http://169.254.169.254/x&quot; "><w:r><w:t>r</w:t></w:r></w:fldSimple>""",
      // instruction in a deleted run
      """<w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:delInstrText>INCLUDEPICTURE "http://169.254.169.254/x"</w:delInstrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""",
      // a field name LibreOffice may know that is not a known local field
      """<w:fldSimple w:instr=" SOMEFUTUREFIELD &quot;http://169.254.169.254/x&quot; "><w:r><w:t>r</w:t></w:r></w:fldSimple>""",
    ],
  )
  fun `removes remote field instructions however they are written`(paragraphXml: String) {
    val cleaned = DocxExternalContent.remove(docxWithBody("<w:p>$paragraphXml</w:p>"))

    documentXml(cleaned).assert.doesNotContain("169.254.169.254")
  }

  @Test
  fun `removes remote field instructions under another namespace prefix`() {
    val body =
      """<x:p><x:r><x:fldChar x:fldCharType="begin"/></x:r>""" +
        """<x:r><x:instrText>INCLUDETEXT "http://169.254.169.254/x"</x:instrText></x:r>""" +
        """<x:r><x:fldChar x:fldCharType="end"/></x:r></x:p>"""

    val cleaned = DocxExternalContent.remove(docxWithBody(body, prefix = "x"))

    documentXml(cleaned).assert.doesNotContain("169.254.169.254")
  }

  @Test
  fun `keeps local fields`() {
    val body =
      """<w:p><w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText> PAGE </w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r></w:p>"""

    val cleaned = DocxExternalContent.remove(docxWithBody(body))

    documentXml(cleaned).assert.contains("PAGE")
  }

  @Test
  fun `blanks a remote field nested in a local field and keeps the outer one`() {
    val body =
      """<w:p><w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText> IF 1 = 1 "</w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:instrText> INCLUDETEXT "http://169.254.169.254/x" </w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r>""" +
        """<w:r><w:instrText>" "no" </w:instrText></w:r><w:r><w:fldChar w:fldCharType="end"/></w:r></w:p>"""

    val xml = documentXml(DocxExternalContent.remove(docxWithBody(body)))

    xml.assert.doesNotContain("169.254.169.254")
    xml.assert.contains("IF 1 = 1")
  }

  @Test
  fun `keeps citation manager fields`() {
    val body =
      """<w:p><w:r><w:fldChar w:fldCharType="begin"/></w:r>""" +
        """<w:r><w:instrText> ADDIN ZOTERO_ITEM CSL_CITATION {"citationID":"x1"} </w:instrText></w:r>""" +
        """<w:r><w:fldChar w:fldCharType="end"/></w:r></w:p>"""

    documentXml(DocxExternalContent.remove(docxWithBody(body))).assert.contains("ZOTERO_ITEM")
  }

  private fun docxWithBody(
    body: String,
    prefix: String = "w",
  ): ByteArray {
    val docx = XWPFDocument().use { ByteArrayOutputStream().also { out -> it.write(out) }.toByteArray() }
    val ns = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    val xml =
      """<?xml version="1.0" encoding="UTF-8"?><$prefix:document xmlns:$prefix="$ns">""" +
        """<$prefix:body>$body</$prefix:body></$prefix:document>"""
    return OPCPackage.open(docx.inputStream()).use { pkg ->
      pkg.getPartsByName(Regex("/word/document.xml").toPattern()).single().outputStream.use {
        it.write(xml.toByteArray())
      }
      ByteArrayOutputStream().also { pkg.save(it) }.toByteArray()
    }
  }

  private fun documentXml(docx: ByteArray): String =
    OPCPackage.open(docx.inputStream()).use { pkg ->
      pkg.getPartsByName(Regex("/word/document.xml").toPattern()).single().inputStream.use {
        it.readBytes().toString(Charsets.UTF_8)
      }
    }
}
