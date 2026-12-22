package io.tolgee.formats.docx

import org.apache.poi.openxml4j.opc.OPCPackage
import org.apache.poi.openxml4j.opc.PackagePart
import org.apache.poi.openxml4j.opc.PackageRelationshipTypes
import org.apache.poi.openxml4j.opc.TargetMode
import org.apache.poi.util.XMLHelper
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayOutputStream
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

/**
 * The renderer (LibreOffice) fetches linked images, templates and field targets while laying a document out, so an
 * uploaded DOCX could make it call any URL from inside our network.
 */
object DocxExternalContent {
  private val WORD_NAMESPACES =
    setOf(
      "http://schemas.openxmlformats.org/wordprocessingml/2006/main",
      "http://purl.oclc.org/ooxml/wordprocessingml/main",
    )

  // Allowlist: LibreOffice knows remote fields under more spellings than a blocklist can follow. A blanked
  // instruction only stops the field from updating, its last result text stays.
  private val LOCAL_FIELDS =
    setOf(
      "ADVANCE",
      "AUTHOR",
      "AUTONUM",
      "AUTONUMLGL",
      "AUTONUMOUT",
      "BIBLIOGRAPHY",
      "CITATION",
      "COMMENTS",
      "CREATEDATE",
      "DATE",
      "DOCPROPERTY",
      "DOCVARIABLE",
      "EDITTIME",
      "EQ",
      "FILENAME",
      "FILLIN",
      "FORMCHECKBOX",
      "FORMDROPDOWN",
      "FORMTEXT",
      "GOTOBUTTON",
      "HYPERLINK",
      "IF",
      "INDEX",
      "KEYWORDS",
      "LASTSAVEDBY",
      "LISTNUM",
      "MACROBUTTON",
      "MERGEFIELD",
      "NOTEREF",
      "NUMCHARS",
      "NUMPAGES",
      "NUMWORDS",
      "PAGE",
      "PAGEREF",
      "PRINTDATE",
      "QUOTE",
      "REF",
      "REVNUM",
      "SAVEDATE",
      "SECTION",
      "SECTIONPAGES",
      "SEQ",
      "SET",
      "STYLEREF",
      "SUBJECT",
      "SYMBOL",
      "TA",
      "TC",
      "TIME",
      "TITLE",
      "TOA",
      "TOC",
      "USERINITIALS",
      "USERNAME",
      "XE",
    )

  fun remove(docx: ByteArray): ByteArray =
    OPCPackage.open(docx.inputStream()).use { pkg ->
      pkg.parts.filter { !it.isRelationshipPart }.forEach { part ->
        part.relationships
          .filter {
            it.targetMode == TargetMode.EXTERNAL &&
              it.relationshipType != PackageRelationshipTypes.HYPERLINK_PART
          }.forEach { part.removeRelationship(it.id) }
        if (part.partName.name.startsWith("/word/") && part.contentType.endsWith("+xml")) blankRemoteFields(part)
      }
      ByteArrayOutputStream().also { pkg.save(it) }.toByteArray()
    }

  private fun blankRemoteFields(part: PackagePart) {
    val document = part.inputStream.use { XMLHelper.newDocumentBuilder().parse(it) }
    if (!blankRemoteFields(document)) return
    part.outputStream.use { XMLHelper.newTransformer().transform(DOMSource(document), StreamResult(it)) }
  }

  /** LibreOffice joins every instrText of a complex field before parsing it, so a field name can be split over runs. */
  private fun blankRemoteFields(document: Document): Boolean {
    var changed = false
    val open = ArrayDeque<ComplexField>()
    val elements = document.getElementsByTagNameNS("*", "*")
    for (i in 0 until elements.length) {
      val element = elements.item(i) as Element
      if (element.namespaceURI !in WORD_NAMESPACES) continue
      when (element.localName) {
        "fldSimple" -> {
          val instr = element.getAttributeNodeNS(element.namespaceURI, "instr") ?: continue
          if (instr.value.isBlank() || !isRemote(instr.value)) continue
          instr.value = ""
          changed = true
        }
        "fldChar" ->
          when (element.getAttributeNS(element.namespaceURI, "fldCharType")) {
            "begin" -> open.addLast(ComplexField())
            "separate" -> changed = open.lastOrNull()?.blankIfRemote() == true || changed
            "end" -> changed = open.removeLastOrNull()?.blankIfRemote() == true || changed
          }
        "instrText" -> {
          val field = open.lastOrNull()?.takeIf { !it.closed }
          if (field != null) {
            field.instrTexts.add(element)
            continue
          }
          if (element.textContent.isBlank() || !isRemote(element.textContent)) continue
          element.textContent = ""
          changed = true
        }
      }
    }
    return open.fold(changed) { acc, field -> field.blankIfRemote() || acc }
  }

  private fun isRemote(instruction: String): Boolean {
    val trimmed = instruction.trim()
    if (trimmed.startsWith("=")) return false
    val name =
      Regex("^\"([^\"]*)\"|^\\S+")
        .find(trimmed)
        ?.let { it.groupValues[1].ifEmpty { it.value } }
        ?.trim()
        ?.uppercase()
        .orEmpty()
    return name !in LOCAL_FIELDS
  }

  private class ComplexField {
    val instrTexts = mutableListOf<Element>()
    var closed = false

    fun blankIfRemote(): Boolean {
      if (closed) return false
      closed = true
      if (!isRemote(instrTexts.joinToString("") { it.textContent })) return false
      instrTexts.forEach { it.textContent = "" }
      return instrTexts.isNotEmpty()
    }
  }
}
