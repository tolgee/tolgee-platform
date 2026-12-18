package io.tolgee.ee.component.gitIntegration

import io.tolgee.constants.Message

/**
 * Apple `.strings` and `.stringsdict`. A language has one of each, and a key is in the first or
 * the second by whether it is a plural, so a key the export writes to one leaves the other.
 */
object AppleStringsGitFileFormat : WholeFileGitFormat() {
  const val STRINGS = "strings"
  const val STRINGSDICT = "stringsdict"

  override fun read(text: String): GitFileEntriesInterface? {
    if (isPropertyList(text)) return XmlEntries.read(text, root = "dict", keyed = true)
    return StringsEntries.read(text)
  }

  /** A `.strings` file can be kept as a property list too. Its entries cannot be put into a file of the other kind. */
  override fun merge(
    existing: String?,
    exported: String,
  ): GitMergedFile {
    if (existing != null && isPropertyList(existing) != isPropertyList(exported)) {
      throw GitFileMergeException(Message.GIT_REPOSITORY_FILE_INVALID)
    }
    return super.merge(existing, exported)
  }

  private fun isPropertyList(text: String) = text.trimStart(BOM, ' ', '\t', '\r', '\n').startsWith("<")

  override fun companionOf(path: String): String? {
    if (path.endsWith(".$STRINGS")) return path.removeSuffix(STRINGS) + STRINGSDICT
    if (path.endsWith(".$STRINGSDICT")) return path.removeSuffix(STRINGSDICT) + STRINGS
    return null
  }

  internal const val BOM = '\uFEFF'
}

/** The entries of a `.strings` file: `"key" = "value";` with the comments above them. */
internal class StringsEntries private constructor(
  private val text: String,
  override val entries: List<GitFileEntry>,
) : GitFileEntriesInterface {
  override fun withKept(
    kept: List<KeptEntry>,
    from: GitFileEntriesInterface,
  ): String {
    if (kept.isEmpty()) return text
    if (entries.isEmpty()) {
      val gap = SEPARATOR.takeIf { text.isNotEmpty() && !text.endsWith(SEPARATOR) }.orEmpty()
      return text + gap + kept.joinToString("") { it.entry.raw + SEPARATOR }
    }
    val result = StringBuilder(text)
    kept
      .groupBy { it.anchorId }
      .map { (anchorId, group) -> insertionOf(anchorId, group.map { it.entry }) }
      .sortedByDescending { it.first }
      .forEach { (place, inserted) -> result.insert(place, inserted) }
    return result.toString()
  }

  private fun insertionOf(
    anchorId: String?,
    group: List<GitFileEntry>,
  ): Pair<Int, String> {
    val anchor = anchorId?.let { id -> entries.first { it.id == id } }
    if (anchor == null) return entries.first().start to group.joinToString("") { it.raw + SEPARATOR }
    return anchor.end to group.joinToString("") { SEPARATOR + it.raw }
  }

  override fun without(removed: List<GitFileEntry>): String {
    val result = StringBuilder(text)
    removed.sortedByDescending { it.start }.forEach { result.delete(it.start, afterBlankLines(it.end)) }
    return result.toString()
  }

  private fun afterBlankLines(offset: Int): Int {
    var end = offset
    while (end < text.length && text[end].isWhitespace()) end++
    return end
  }

  private class Reader(
    private val text: String,
  ) {
    var index = 0

    fun skipWhitespace() {
      while (index < text.length && text[index].isWhitespace()) index++
    }

    val isAtEnd get() = index >= text.length

    fun startsWith(prefix: String) = text.startsWith(prefix, index)

    /** False when the comment does not end. */
    fun skipComment(): Boolean {
      val end =
        when {
          startsWith("/*") -> text.indexOf("*/", index).takeIf { it >= 0 }?.plus(2) ?: return false
          else -> text.indexOf('\n', index).takeIf { it >= 0 } ?: text.length
        }
      index = end
      return true
    }

    /** A quoted string or a bare word, as it is written. Null when there is none. */
    fun token(): String? {
      val start = index
      if (!isAtEnd && text[index] == '"') {
        index++
        while (!isAtEnd && text[index] != '"') {
          if (text[index] == '\\') index++
          index++
        }
        if (isAtEnd) return null
        index++
        return text.substring(start, index)
      }
      while (!isAtEnd && !text[index].isWhitespace() && text[index] !in "=;\"") index++
      return text.substring(start, index).takeIf { it.isNotEmpty() }
    }

    fun skip(char: Char): Boolean {
      skipWhitespace()
      if (isAtEnd || text[index] != char) return false
      index++
      return true
    }
  }

  companion object {
    private const val SEPARATOR = "\n\n"
    private val WHITESPACE = Regex("\\s+")

    /** Null for a text that is not a `.strings` file. */
    fun read(text: String): StringsEntries? {
      val reader = Reader(text)
      if (text.startsWith(AppleStringsGitFileFormat.BOM)) reader.index = 1
      val entries = mutableListOf<GitFileEntry>()
      var commentStart: Int? = null
      while (true) {
        reader.skipWhitespace()
        if (reader.isAtEnd) return StringsEntries(text, entries)
        val start = reader.index
        if (reader.startsWith("/*") || reader.startsWith("//")) {
          commentStart = commentStart ?: start
          if (!reader.skipComment()) return null
          continue
        }
        val key = reader.token() ?: return null
        if (!reader.skip('=')) return null
        reader.skipWhitespace()
        reader.token() ?: return null
        if (!reader.skip(';')) return null
        val end = reader.index
        entries.add(
          GitFileEntry(
            id = unquoted(key),
            start = commentStart ?: start,
            end = end,
            raw = text.substring(commentStart ?: start, end),
            value = text.substring(start, end).replace(WHITESPACE, " "),
          ),
        )
        commentStart = null
      }
    }

    private fun unquoted(key: String): String {
      if (!key.startsWith('"')) return key
      return key.substring(1, key.length - 1).replace("\\\"", "\"").replace("\\\\", "\\")
    }
  }
}
