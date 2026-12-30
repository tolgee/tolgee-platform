package io.tolgee.ee.component.gitIntegration

/**
 * The children of the first [root] element with their places in the text.
 *
 * In a property list ([keyed]) an entry is a `<key>` with the element after it. Otherwise every
 * child is an entry, named by its `name` attribute.
 */
internal class XmlEntries private constructor(
  private val text: String,
  private val root: String,
  override val entries: List<GitFileEntry>,
  private val rootStart: Int,
  private val rootTagEnd: Int,
  /** Where the closing tag of the root starts, or null for a root that is closed in its own tag. */
  private val closingStart: Int?,
) : GitFileEntriesInterface {
  override fun withKept(
    kept: List<KeptEntry>,
    from: GitFileEntriesInterface,
  ): String {
    if (kept.isEmpty()) return text
    if (entries.isEmpty()) return withAppended(kept.map { it.entry }, from)
    val body = StringBuilder(text)
    kept
      .groupBy({ placeOf(it.anchorId) }, { it.entry })
      .toSortedMap(compareByDescending { it })
      .forEach { (place, group) -> body.insert(place, group.joinToString("") { indent() + it.raw + LINE_END }) }
    return body.replaceRange(rootStart, rootTagEnd, rootTagWith(from)).toString()
  }

  private fun placeOf(anchorId: String?): Int {
    val anchor = anchorId?.let { id -> entries.first { it.id == id } } ?: return lineStart(entries.first().start)
    return lineEnd(anchor.end)
  }

  private fun withAppended(
    kept: List<GitFileEntry>,
    from: GitFileEntriesInterface,
  ): String {
    val added = kept.joinToString("") { indent() + it.raw + LINE_END }
    val open = text.substring(0, rootStart) + rootTagWith(from)
    if (closingStart != null) {
      val closingLine = lineStart(closingStart)
      return open + text.substring(rootTagEnd, closingLine) + added + text.substring(closingLine)
    }
    return open + LINE_END + added + "</$root>" + text.substring(rootTagEnd)
  }

  private fun rootTagWith(from: GitFileEntriesInterface): String {
    val rootEnd =
      text
        .substring(rootStart, rootTagEnd)
        .removeSuffix(">")
        .removeSuffix("/")
        .trimEnd()
    return rootEnd + attributesMissingFrom(from) + ">"
  }

  /** A kept entry can use a namespace that only the root of its own file declares (`tools:ignore`). */
  private fun attributesMissingFrom(other: GitFileEntriesInterface): String {
    if (other !is XmlEntries) return ""
    val own = rootAttributes().map { it.groupValues[1] }.toSet()
    return other.rootAttributes().filter { it.groupValues[1] !in own }.joinToString("") { " " + it.value }
  }

  private fun rootAttributes() = ATTRIBUTE.findAll(text.substring(rootStart, rootTagEnd)).toList()

  override fun without(removed: List<GitFileEntry>): String {
    val result = StringBuilder(text)
    var removedFrom = text.length
    removed.sortedByDescending { it.start }.forEach {
      val end = minOf(lineEnd(it.end), removedFrom)
      removedFrom = lineStart(it.start)
      result.delete(removedFrom, end)
    }
    return result.toString()
  }

  private fun indent(): String {
    val first = entries.firstOrNull() ?: return DEFAULT_INDENT
    return text.substring(lineStart(first.start), first.start).takeIf { it.isBlank() } ?: DEFAULT_INDENT
  }

  private fun lineStart(offset: Int): Int {
    var start = offset
    while (start > 0 && text[start - 1] in " \t") start--
    return start
  }

  private fun lineEnd(offset: Int): Int {
    var end = offset
    while (end < text.length && text[end] in " \t\r") end++
    if (end < text.length && text[end] == '\n') end++
    return end
  }

  private class Element(
    /** Where the comment directly above the element starts, or the element itself. */
    val start: Int,
    val tagStart: Int,
    val end: Int,
    val startTag: String,
  )

  companion object {
    private const val LINE_END = "\n"
    private const val DEFAULT_INDENT = "  "
    private const val KEY_TAG = "key"
    private val TEXT_TAGS = setOf("string", "plurals", "string-array")
    private val TAG_NAME = Regex("^<([^\\s/>]+)")
    private val NAME_ATTRIBUTE = Regex("\\sname\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private val PRODUCT_ATTRIBUTE = Regex("\\sproduct\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private val ATTRIBUTE = Regex("([^\\s=<>/]+)\\s*=\\s*(\"[^\"]*\"|'[^']*')")

    /** The export writes a key with every other character as an underscore, and Android reads `a.b` as `a_b` too. */
    private val NOT_IN_A_NAME = Regex("[^a-zA-Z0-9_]+")
    private const val DEFAULT_PRODUCT = "default"

    /** Spacing within a line is part of a text: Android keeps it inside quotes, a property list always. */
    private val WHITESPACE = Regex("\\s+")
    private val ENTITY = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|lt|gt|quot|apos|amp);")
    private val NAMED_ENTITIES = mapOf("lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "amp" to "&")

    /** Null when the text has no [root] element or the element does not end. */
    fun read(
      text: String,
      root: String,
      keyed: Boolean,
    ): XmlEntries? {
      val rootStart =
        Regex("<$root(?=[\\s/>])")
          .findAll(text)
          .map { it.range.first }
          .firstOrNull { text.lastIndexOf("<!--", it) <= text.lastIndexOf("-->", it) } ?: return null
      val rootTagEnd = tagEnd(text, rootStart) ?: return null
      if (text[rootTagEnd - 2] == '/') return XmlEntries(text, root, emptyList(), rootStart, rootTagEnd, null)
      val entries = mutableListOf<GitFileEntry>()
      var index = rootTagEnd
      var depth = 0
      var commentStart: Int? = null
      var entryStart = 0
      var entryTag = ""
      var key: Element? = null
      while (true) {
        val next = text.indexOf('<', index)
        if (next < 0) return null
        if (depth == 0 && text.substring(index, next).isNotBlank()) commentStart = null
        val isComment = text.startsWith("<!--", next)
        val end =
          when {
            isComment -> closed(text, next, "-->")
            text.startsWith("<![CDATA[", next) -> closed(text, next, "]]>")
            text.startsWith("<?", next) -> closed(text, next, "?>")
            else -> tagEnd(text, next)
          } ?: return null
        val isClosing = text.startsWith("</", next)
        val isTag = !text.startsWith("<!", next) && !text.startsWith("<?", next)
        if (isComment && depth == 0) commentStart = commentStart ?: next
        if (isClosing && depth == 0) return XmlEntries(text, root, entries, rootStart, rootTagEnd, next)
        if (isTag && !isClosing && depth == 0) {
          entryStart = next
          entryTag = text.substring(next, end)
        }
        if (isTag && !isClosing && text[end - 2] != '/') depth++
        if (isClosing) depth--
        if (isTag && depth == 0) {
          val element = Element(commentStart ?: entryStart, entryStart, end, entryTag)
          val isKey = keyed && key == null && tagOf(entryTag) == KEY_TAG
          if (isKey) key = element
          if (!isKey) entries.add(entry(text, key ?: element, end, keyed))
          if (!isKey) key = null
          commentStart = null
        }
        index = end
      }
    }

    private fun entry(
      text: String,
      first: Element,
      end: Int,
      keyed: Boolean,
    ): GitFileEntry {
      val raw = text.substring(first.start, end)
      val value =
        text.substring(first.tagStart, end).replace(WHITESPACE) { run -> run.value.takeIf { '\n' !in it } ?: " " }
      return GitFileEntry(idOf(text, first, keyed), first.start, end, raw, value)
    }

    private fun decode(entity: String): String? {
      NAMED_ENTITIES[entity]?.let { return it }
      val codePoint = entity.removePrefix("#x").takeIf { it != entity }?.toIntOrNull(16) ?: entity.drop(1).toIntOrNull()
      if (codePoint == null || !Character.isValidCodePoint(codePoint)) return null
      return String(Character.toChars(codePoint))
    }

    /** The same for a string, a plural and an array of one name, so a text that changed its kind is not kept twice. */
    private fun idOf(
      text: String,
      first: Element,
      keyed: Boolean,
    ): String {
      if (keyed) {
        val inner = text.substring(first.tagStart + first.startTag.length, first.end).substringBeforeLast("</")
        return ENTITY.replace(inner) { decode(it.groupValues[1]) ?: it.value }
      }
      val tag = tagOf(first.startTag)
      val name = NAME_ATTRIBUTE.find(first.startTag)?.let { it.groupValues[2] + it.groupValues[3] } ?: first.startTag
      val kind = tag.takeIf { it !in TEXT_TAGS } ?: "text"
      val product = PRODUCT_ATTRIBUTE.find(first.startTag)?.let { it.groupValues[2] + it.groupValues[3] }
      val variant = product?.takeIf { it != DEFAULT_PRODUCT }?.let { "@$it" }.orEmpty()
      return "$kind:${name.replace(NOT_IN_A_NAME, "_")}$variant"
    }

    private fun tagOf(startTag: String) =
      TAG_NAME
        .find(startTag)
        ?.groupValues
        ?.get(1)
        .orEmpty()

    private fun closed(
      text: String,
      from: Int,
      closing: String,
    ): Int? = text.indexOf(closing, from).takeIf { it >= 0 }?.plus(closing.length)

    /** The end of the tag that starts at [from], after its `>`. A `>` inside an attribute value does not end it. */
    private fun tagEnd(
      text: String,
      from: Int,
    ): Int? {
      var quote: Char? = null
      for (index in from until text.length) {
        val char = text[index]
        if (quote != null) {
          if (char == quote) quote = null
          continue
        }
        if (char == '"' || char == '\'') quote = char
        if (char == '>') return index + 1
      }
      return null
    }
  }
}
