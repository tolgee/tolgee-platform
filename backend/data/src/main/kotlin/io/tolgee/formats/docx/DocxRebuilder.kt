package io.tolgee.formats.docx

import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayOutputStream
import java.io.InputStream

object DocxRebuilder {
  private const val XML_NS = "http://www.w3.org/XML/1998/namespace"

  /** [translations] maps segment position to ICU text; positions without a translation keep the original. */
  fun rebuild(
    original: InputStream,
    translations: Map<Int, String>,
  ): ByteArray =
    XWPFDocument(original).use { doc ->
      DocxParagraphWalker.segments(doc).forEachIndexed { position, walked ->
        val translation = translations[position] ?: return@forEachIndexed
        replaceContent(walked.paragraph.ctp.domNode as Element, walked.content, translation)
      }
      ByteArrayOutputStream().also { doc.write(it) }.toByteArray()
    }

  private fun replaceContent(
    paragraph: Element,
    content: DocxParagraphContent,
    translation: String,
  ) {
    val tokens =
      DocxTranslationTokenizer.tokenize(
        translation,
        content.tagTemplates.keys,
        content.codeNodes.keys,
        content.text,
      )
    val output = mutableListOf<Node>()
    val openTags = ArrayDeque<String>()
    val usedCodes = mutableSetOf<String>()
    var openHyperlink: Pair<String, Node>? = null

    tokens.forEach { token ->
      when (token) {
        is DocxTranslationTokenizer.Token.Open -> openTags.addLast(token.name)
        is DocxTranslationTokenizer.Token.Close -> {
          val index = openTags.lastIndexOf(token.name)
          if (index >= 0) openTags.removeAt(index)
        }
        is DocxTranslationTokenizer.Token.Code -> {
          if (!usedCodes.add(token.name)) return@forEach
          output += content.codeNodes.getValue(token.name)
          openHyperlink = null
        }
        is DocxTranslationTokenizer.Token.Text -> {
          val tag = openTags.lastOrNull()
          val template = tag?.let { content.tagTemplates[it] } ?: content.baseTemplate
          val runs = textRuns(paragraph, token.text, template.rPr)
          val hyperlinkTemplate = template.hyperlink
          if (tag == null || hyperlinkTemplate == null) {
            output += runs
            openHyperlink = null
            return@forEach
          }
          val hyperlink =
            openHyperlink?.takeIf { it.first == tag }?.second
              ?: hyperlinkTemplate.cloneNode(false).also {
                output += it
                openHyperlink = tag to it
              }
          runs.forEach { hyperlink.appendChild(it) }
        }
      }
    }
    content.codeNodes
      .filterKeys { it !in usedCodes }
      .values
      .forEach { output += it }

    paragraph.elementChildren().filter { it.localName != "pPr" }.forEach { paragraph.removeChild(it) }
    (content.leadingMarkers + output + content.trailingMarkers).forEach { paragraph.appendChild(it) }
  }

  private fun textRuns(
    paragraph: Element,
    text: String,
    rPr: Node?,
  ): List<Node> {
    val document = paragraph.ownerDocument
    val run = document.createElementNS(W_NS, "w:r")
    rPr?.let { run.appendChild(it.cloneNode(true)) }
    text.split("\n").forEachIndexed { index, line ->
      if (index > 0) run.appendChild(document.createElementNS(W_NS, "w:br"))
      if (line.isEmpty()) return@forEachIndexed
      val t = document.createElementNS(W_NS, "w:t")
      t.setAttributeNS(XML_NS, "xml:space", "preserve")
      t.appendChild(document.createTextNode(line))
      run.appendChild(t)
    }
    return listOf(run)
  }
}
