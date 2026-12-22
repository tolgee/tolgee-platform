package io.tolgee.formats.docx

import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes
import org.apache.poi.openxml4j.opc.TargetMode
import java.io.ByteArrayOutputStream

/**
 * The renderer (LibreOffice) fetches linked images, templates and field targets while laying a document out, so an
 * uploaded DOCX could make it call any URL from inside our network.
 */
object DocxExternalContent {
  private val REMOTE_FIELDS = "INCLUDEPICTURE|INCLUDETEXT|LINK|IMPORT|DDE|DDEAUTO"
  private val INSTR_TEXT = Regex("""(<w:instrText\b[^>]*>)\s*(?:$REMOTE_FIELDS)\b[^<]*(</w:instrText>)""")
  private val FLD_SIMPLE_INSTR = Regex("""(\bw:instr=")\s*(?:$REMOTE_FIELDS)\b[^"]*(")""")

  fun remove(docx: ByteArray): ByteArray =
    OPCPackage.open(docx.inputStream()).use { pkg ->
      pkg.parts.filter { !it.isRelationshipPart }.forEach { part ->
        part.relationships
          .filter {
            it.targetMode == TargetMode.EXTERNAL &&
              it.relationshipType != PackageRelationshipTypes.HYPERLINK_PART
          }.forEach { part.removeRelationship(it.id) }
        if (!part.partName.name.startsWith("/word/") || !part.contentType.endsWith("+xml")) return@forEach
        val xml = part.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        val cleaned = xml.replace(INSTR_TEXT, "$1$2").replace(FLD_SIMPLE_INSTR, "$1$2")
        if (cleaned != xml) part.outputStream.use { it.write(cleaned.toByteArray(Charsets.UTF_8)) }
      }
      ByteArrayOutputStream().also { pkg.save(it) }.toByteArray()
    }
}
