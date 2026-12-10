package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

/**
 * Android and Compose resources. The file is written as exported, and the entries of the
 * repository's file that the export does not have follow at the end, copied as they are.
 */
object AndroidGitFileFormat : GitFileFormatInterface {
  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    val written = requireNotNull(XmlResources.read(exported)) { "The exported file has no resources" }
    if (existing == null) return GitMergedFile(exported, changedKeys = 0, addedKeys = written.entries.size)
    val before = XmlResources.read(existing) ?: throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    val beforeById = before.entries.associateBy { it.id }
    val writtenIds = written.entries.map { it.id }.toSet()
    return GitMergedFile(
      content = written.withAppended(before.entries.filter { it.id !in writtenIds }),
      changedKeys = written.entries.count { entry -> beforeById[entry.id]?.let { it.value != entry.value } == true },
      addedKeys = written.entries.count { it.id !in beforeById },
    )
  }

  override fun keepExisting(
    exported: String,
    reference: String,
  ): String? {
    val wanted =
      XmlResources
        .read(reference)
        ?.entries
        ?.map { it.id }
        ?.toSet() ?: return null
    val written = XmlResources.read(exported) ?: return exported
    if (written.entries.none { it.id in wanted }) return null
    return written.without(written.entries.filter { it.id !in wanted })
  }
}

internal class XmlEntry(
  /** The same for a string, a plural and an array of one name, so a text that changed its kind is not kept twice. */
  val id: String,
  /** From the comment directly above the entry to its end. */
  val start: Int,
  val end: Int,
  val raw: String,
  /** The entry without the comment, with every run of whitespace as one space. */
  val value: String,
)

/** The children of `<resources>` with their places in [text], found without changing a character. */
internal class XmlResources private constructor(
  private val text: String,
  val entries: List<XmlEntry>,
  private val rootTagEnd: Int,
  /** Where `</resources>` starts, or null for a root that is closed in its own tag. */
  private val closingStart: Int?,
) {
  fun withAppended(kept: List<XmlEntry>): String {
    if (kept.isEmpty()) return text
    val added = kept.joinToString("") { indent() + it.raw + LINE_END }
    if (closingStart != null) return text.substring(0, closingStart) + added + text.substring(closingStart)
    val open = text.substring(0, rootTagEnd).removeSuffix("/>").trimEnd() + ">"
    return open + LINE_END + added + "</$ROOT>" + text.substring(rootTagEnd)
  }

  fun without(removed: List<XmlEntry>): String {
    val result = StringBuilder(text)
    removed.sortedByDescending { it.start }.forEach { result.delete(lineStart(it.start), lineEnd(it.end)) }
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

  companion object {
    private const val ROOT = "resources"
    private const val LINE_END = "\n"
    private const val DEFAULT_INDENT = "  "
    private val TEXT_TAGS = setOf("string", "plurals", "string-array")
    private val ROOT_START = Regex("<$ROOT(?=[\\s/>])")
    private val TAG_NAME = Regex("^<([^\\s/>]+)")
    private val NAME_ATTRIBUTE = Regex("\\sname\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private val WHITESPACE = Regex("\\s+")

    /** Null when [text] has no `<resources>` or the element does not end. */
    fun read(text: String): XmlResources? {
      val root = ROOT_START.find(text) ?: return null
      val rootTagEnd = tagEnd(text, root.range.first) ?: return null
      if (text[rootTagEnd - 2] == '/') return XmlResources(text, emptyList(), rootTagEnd, null)
      val entries = mutableListOf<XmlEntry>()
      var index = rootTagEnd
      var depth = 0
      var commentStart: Int? = null
      var entryStart = 0
      var entryTag = ""
      while (true) {
        val next = text.indexOf('<', index)
        if (next < 0) return null
        if (depth == 0 && text.substring(index, next).isNotBlank()) commentStart = null
        val end =
          when {
            text.startsWith("<!--", next) -> closed(text, next, "-->")
            text.startsWith("<![CDATA[", next) -> closed(text, next, "]]>")
            text.startsWith("<?", next) -> closed(text, next, "?>")
            else -> tagEnd(text, next)
          } ?: return null
        val isComment = text.startsWith("<!--", next)
        val isClosing = text.startsWith("</", next)
        val isTag = !isComment && !text.startsWith("<!", next) && !text.startsWith("<?", next)
        if (isComment && depth == 0) commentStart = commentStart ?: next
        if (isClosing && depth == 0) return XmlResources(text, entries, rootTagEnd, next)
        if (isTag && !isClosing && depth == 0) {
          entryStart = next
          entryTag = text.substring(next, end)
        }
        if (isTag && !isClosing && text[end - 2] != '/') depth++
        if (isClosing) depth--
        if (isTag && depth == 0) {
          entries.add(entry(text, commentStart ?: entryStart, entryStart, end, entryTag))
          commentStart = null
        }
        index = end
      }
    }

    private fun entry(
      text: String,
      start: Int,
      entryStart: Int,
      end: Int,
      startTag: String,
    ): XmlEntry {
      val tag =
        TAG_NAME
          .find(startTag)
          ?.groupValues
          ?.get(1)
          .orEmpty()
      val name = NAME_ATTRIBUTE.find(startTag)?.let { it.groupValues[2] + it.groupValues[3] } ?: startTag
      val kind = tag.takeIf { it !in TEXT_TAGS } ?: "text"
      val value = text.substring(entryStart, end).replace(WHITESPACE, " ")
      return XmlEntry("$kind:$name", start, end, text.substring(start, end), value)
    }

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
