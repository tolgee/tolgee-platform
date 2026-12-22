package io.tolgee.formats.docx

import io.tolgee.formats.escapeIcu
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.w3c.dom.Element
import org.w3c.dom.Node

internal const val W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"

class RunTemplate(
  val rPr: Node?,
  val hyperlink: Node?,
)

/**
 * A paragraph as translatable text: formatting that differs from the paragraph's base run properties becomes
 * numbered ICU tags, content that must not change (tabs, breaks, footnote references, fields, images) becomes
 * `{cN}` placeholders. Holds detached copies of everything needed to write the paragraph back.
 */
class DocxParagraphContent private constructor(
  val text: String,
  val hasText: Boolean,
  val inlineCodes: Map<String, String>,
  val baseTemplate: RunTemplate,
  val tagTemplates: Map<String, RunTemplate>,
  val codeNodes: Map<String, List<Node>>,
  val leadingMarkers: List<Node>,
  val trailingMarkers: List<Node>,
) {
  companion object {
    private val IGNORED_RPR_CHILDREN = setOf("lang", "noProof")
    private val COMPLEX_SCRIPT_TWINS = setOf("bCs", "iCs")

    fun parse(paragraph: XWPFParagraph): DocxParagraphContent {
      val collector = Collector()
      (paragraph.ctp.domNode as Element).elementChildren().forEach { collector.paragraphChild(it, null) }
      return build(collector)
    }

    private fun build(collector: Collector): DocxParagraphContent {
      val textItems = collector.items.filterIsInstance<TextItem>()
      val baseCandidates = textItems.filter { it.hyperlink == null }.ifEmpty { textItems }
      val baseKey =
        baseCandidates
          .groupBy { it.rPrKey }
          .minWithOrNull(
            compareBy<Map.Entry<String, List<TextItem>>> { (_, items) ->
              localNamesByCanonicalForm(items.first().rPr).size
            }.thenByDescending { (_, items) -> items.sumOf { it.text.length } },
          )?.key
      val baseRPr = baseCandidates.firstOrNull { it.rPrKey == baseKey }?.rPr

      val text = StringBuilder()
      val inlineCodes = linkedMapOf<String, String>()
      val tagTemplates = mutableMapOf<String, RunTemplate>()
      val codeNodes = mutableMapOf<String, List<Node>>()
      val plainText = textItems.joinToString("") { it.text }
      var tagCounter = 0
      var codeCounter = 0

      fun nextTagName(kind: String): String {
        while (true) {
          val name = "$kind${++tagCounter}"
          if ("<$name>" !in plainText && "</$name>" !in plainText) return name
        }
      }
      collector.items.forEach { item ->
        when (item) {
          is CodeItem -> {
            val name = "c${++codeCounter}"
            codeNodes[name] = item.nodes
            inlineCodes[name] = item.description
            text.append("{").append(name).append("}")
          }

          is TextItem -> {
            if (item.hyperlink == null && item.rPrKey == baseKey) {
              text.append(item.text.toString().escapeIcu(false))
              return@forEach
            }
            val kind = tagKind(item, baseRPr)
            val name = nextTagName(kind.first)
            tagTemplates[name] = RunTemplate(item.rPr, item.hyperlink?.cloneNode(false))
            inlineCodes[name] = kind.second
            text.append("<$name>").append(item.text.toString().escapeIcu(false)).append("</$name>")
          }
        }
      }

      return DocxParagraphContent(
        text = text.toString(),
        hasText = textItems.any { it.text.isNotBlank() },
        inlineCodes = inlineCodes,
        baseTemplate = RunTemplate(baseRPr, null),
        tagTemplates = tagTemplates,
        codeNodes = codeNodes,
        leadingMarkers = collector.leadingMarkers,
        trailingMarkers = collector.trailingMarkers,
      )
    }

    private fun tagKind(
      item: TextItem,
      baseRPr: Node?,
    ): Pair<String, String> {
      if (item.hyperlink != null) return "a" to "link"
      val itemProps = localNamesByCanonicalForm(item.rPr)
      val baseProps = localNamesByCanonicalForm(baseRPr)
      if (!itemProps.keys.containsAll(baseProps.keys)) return "t" to "formatting"
      val added = (itemProps - baseProps.keys).values.toSet() - COMPLEX_SCRIPT_TWINS
      return when (added) {
        setOf("b") -> "b" to "bold"
        setOf("i") -> "i" to "italic"
        setOf("u") -> "u" to "underline"
        else -> "t" to "formatting"
      }
    }

    private fun localNamesByCanonicalForm(rPr: Node?): Map<String, String> =
      rPr
        ?.elementChildren()
        ?.filter { it.localName !in IGNORED_RPR_CHILDREN }
        ?.associate { canonical(it) to it.localName }
        ?: emptyMap()

    private fun rPrKey(rPr: Node?): String =
      localNamesByCanonicalForm(rPr)
        .keys
        .sorted()
        .joinToString("")

    private fun canonical(element: Element): String =
      buildString {
        append('<').append(element.localName)
        val attributes = element.attributes
        (0 until attributes.length)
          .map { attributes.item(it) }
          .sortedBy { it.localName ?: it.nodeName }
          .forEach { append(' ').append(it.localName ?: it.nodeName).append('=').append(it.nodeValue) }
        element.elementChildren().forEach { append(canonical(it)) }
        append('>')
      }
  }

  private sealed interface Item

  private class TextItem(
    val rPr: Node?,
    val hyperlink: Element?,
    val text: StringBuilder,
  ) : Item {
    val rPrKey = rPrKey(rPr)
  }

  private class CodeItem(
    val description: String,
    val nodes: MutableList<Node> = mutableListOf(),
  ) : Item

  private class Collector {
    val items = mutableListOf<Item>()
    val leadingMarkers = mutableListOf<Node>()
    val trailingMarkers = mutableListOf<Node>()
    private var field: CodeItem? = null
    private var fieldDepth = 0

    // shortcut: tracked changes are accepted (insertions kept, deletions dropped) on rebuild
    fun paragraphChild(
      node: Element,
      hyperlink: Element?,
    ) {
      when (node.localName) {
        "pPr", "del", "moveFrom", "proofErr" -> return
        "r" -> return addRun(node, hyperlink)
        "hyperlink" -> return node.elementChildren().forEach { paragraphChild(it, node) }
        "ins", "moveTo" -> return node.elementChildren().forEach { paragraphChild(it, hyperlink) }
      }
      field?.let {
        it.nodes += node.cloneNode(true)
        return
      }
      // bookmarks and comment ranges move to the paragraph edges, so cross-reference targets survive
      if (node.localName.endsWith("Start")) {
        leadingMarkers += node
        return
      }
      if (node.localName.endsWith("End")) {
        trailingMarkers += node
        return
      }
      items += CodeItem(describe(node)).also { it.nodes += node.cloneNode(true) }
    }

    // shortcut: a complex field spanning several paragraphs (a TOC) locks the rest of its first paragraph
    private fun addRun(
      run: Element,
      hyperlink: Element?,
    ) {
      val rPr = run.elementChildren().firstOrNull { it.localName == "rPr" }
      run.elementChildren().forEach { child ->
        if (child.localName == "rPr") return@forEach
        val currentField = field
        if (currentField != null) {
          currentField.nodes += miniRun(rPr, child, hyperlink)
          trackFieldDepth(child)
          return@forEach
        }
        when (child.localName) {
          "t" -> addText(child.text(), rPr, hyperlink)
          "lastRenderedPageBreak", "delText" -> {}
          "fldChar" -> {
            if (child.getAttributeNS(W_NS, "fldCharType") == "begin") {
              field = CodeItem("field").also { items += it }
              fieldDepth = 0
              field!!.nodes += miniRun(rPr, child, hyperlink)
              trackFieldDepth(child)
              return@forEach
            }
            items += CodeItem("field").also { it.nodes += miniRun(rPr, child, hyperlink) }
          }
          else -> items += CodeItem(describe(child)).also { it.nodes += miniRun(rPr, child, hyperlink) }
        }
      }
    }

    private fun trackFieldDepth(child: Element) {
      if (child.localName != "fldChar") return
      when (child.getAttributeNS(W_NS, "fldCharType")) {
        "begin" -> fieldDepth++
        "end" -> fieldDepth--
      }
      if (fieldDepth == 0) field = null
    }

    private fun addText(
      text: String,
      rPr: Node?,
      hyperlink: Element?,
    ) {
      val last = items.lastOrNull()
      if (last is TextItem && last.hyperlink === hyperlink && last.rPrKey == rPrKey(rPr)) {
        last.text.append(text)
        return
      }
      items += TextItem(rPr?.cloneNode(true), hyperlink, StringBuilder(text))
    }

    private fun miniRun(
      rPr: Node?,
      child: Element,
      hyperlink: Element?,
    ): Node {
      val document = child.ownerDocument
      val run = document.createElementNS(W_NS, "w:r")
      rPr?.let { run.appendChild(it.cloneNode(true)) }
      run.appendChild(child.cloneNode(true))
      if (hyperlink == null) return run
      return hyperlink.cloneNode(false).also { it.appendChild(run) }
    }

    private fun describe(node: Element): String =
      when (node.localName) {
        "tab", "ptab" -> "tab"
        "br", "cr" -> "break"
        "footnoteReference", "endnoteReference" -> "footnote"
        "drawing", "pict", "object" -> "image"
        "fldSimple", "fldChar" -> "field"
        else -> node.localName
      }
  }
}

internal fun Node.elementChildren(): List<Element> {
  val nodes = childNodes
  return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
}

/** XMLBeans' DOM has no getTextContent */
private fun Node.text(): String {
  val nodes = childNodes
  return (0 until nodes.length).joinToString("") { nodes.item(it).nodeValue ?: "" }
}
