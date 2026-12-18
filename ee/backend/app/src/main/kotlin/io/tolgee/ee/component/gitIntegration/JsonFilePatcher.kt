package io.tolgee.ee.component.gitIntegration

data class JsonPatchResult(
  val content: String,
  val changedKeys: Int,
  val addedKeys: Int,
)

class JsonPatchException(
  val reason: Reason,
) : RuntimeException(reason.name) {
  enum class Reason {
    INVALID_JSON,
    STRUCTURE_CONFLICT,
  }
}

/**
 * Brings a JSON translation file from a repository up to date with an exported one, changing
 * nothing but the values that differ and the keys that are missing.
 */
object JsonFilePatcher {
  fun patch(
    original: String,
    exported: String,
  ): JsonPatchResult {
    val source =
      JsonSpanParser(original).parseDocument() as? JsonObjectSpan
        ?: throw JsonPatchException(JsonPatchException.Reason.INVALID_JSON)
    val target =
      runCatching { JsonSpanParser(exported).parseDocument() as JsonObjectSpan }
        .getOrElse { throw IllegalArgumentException("The exported file is not a JSON object", it) }
    val patch = Patch(original, source)
    patch.mergeObject(source, target)
    return JsonPatchResult(patch.apply(), patch.changedKeys, patch.addedKeys)
  }
}

private class Edit(
  val start: Int,
  val end: Int,
  val replacement: String,
)

private class Patch(
  private val text: String,
  root: JsonObjectSpan,
) {
  var changedKeys = 0
  var addedKeys = 0

  private val edits = mutableListOf<Edit>()
  private val lineEnding = detectLineEnding()
  private val indentUnit = detectIndentUnit(root)

  fun mergeObject(
    source: JsonObjectSpan,
    target: JsonObjectSpan,
  ) {
    val sourceByKey = source.members.associateBy { it.key }
    val missing = mutableListOf<JsonMemberSpan>()
    target.members.forEach { member ->
      val existing = sourceByKey[member.key]
      if (existing == null) {
        missing.add(member)
        return@forEach
      }
      mergeValue(existing.value, member.value)
    }
    appendMembers(source, missing.filter { countLeaves(it.value) > 0 })
  }

  fun apply(): String {
    val result = StringBuilder(text)
    edits.sortedByDescending { it.start }.forEach { result.replace(it.start, it.end, it.replacement) }
    return result.toString()
  }

  private fun mergeValue(
    source: JsonSpan,
    target: JsonSpan,
  ) {
    if (countLeaves(target) == 0) return
    when (target) {
      is JsonScalarSpan -> replaceScalar(source, target)
      is JsonObjectSpan -> mergeObject(source as? JsonObjectSpan ?: throw conflict(), target)
      is JsonArraySpan -> mergeArray(source as? JsonArraySpan ?: throw conflict(), target)
    }
  }

  private fun replaceScalar(
    source: JsonSpan,
    target: JsonScalarSpan,
  ) {
    if (source !is JsonScalarSpan) throw conflict()
    if (source.text == target.text) return
    if (source.text == null && text.substring(source.start, source.end) == target.text) return
    edits.add(Edit(source.start, source.end, quote(target.text!!)))
    changedKeys++
  }

  private fun mergeArray(
    source: JsonArraySpan,
    target: JsonArraySpan,
  ) {
    target.items.take(source.items.size).forEachIndexed { index, item -> mergeValue(source.items[index], item) }
    appendItems(source, target.items.drop(source.items.size).dropLastWhile { countLeaves(it) == 0 })
  }

  private fun appendMembers(
    target: JsonObjectSpan,
    members: List<JsonMemberSpan>,
  ) {
    if (members.isEmpty()) return
    addedKeys += members.sumOf { countLeaves(it.value) }
    val last = target.members.lastOrNull()
    if (last == null) {
      fillEmptyObject(target, members)
      return
    }
    val separator = whitespaceBefore(last.keyStart)
    val insertion = members.joinToString("") { "," + separator + renderMember(it, separator, last.valueSeparator) }
    edits.add(Edit(last.value.end, last.value.end, insertion))
  }

  private fun fillEmptyObject(
    target: JsonObjectSpan,
    members: List<JsonMemberSpan>,
  ) {
    val closingIndent = lineIndentAt(target.start)
    val separator = lineEnding + closingIndent + indentUnit
    val body = members.joinToString(",") { separator + renderMember(it, separator, DEFAULT_VALUE_SEPARATOR) }
    edits.add(Edit(target.start + 1, target.end - 1, body + lineEnding + closingIndent))
  }

  private fun appendItems(
    target: JsonArraySpan,
    items: List<JsonSpan>,
  ) {
    if (items.isEmpty()) return
    addedKeys += items.sumOf { countLeaves(it) }
    val last = target.items.lastOrNull()
    if (last == null) {
      val body = items.joinToString(",") { renderItem(it, "", DEFAULT_VALUE_SEPARATOR) }
      edits.add(Edit(target.start + 1, target.end - 1, body))
      return
    }
    val separator = whitespaceBefore(last.start)
    val insertion = items.joinToString("") { "," + separator + renderItem(it, separator, DEFAULT_VALUE_SEPARATOR) }
    edits.add(Edit(last.end, last.end, insertion))
  }

  private fun renderMember(
    member: JsonMemberSpan,
    separator: String,
    valueSeparator: String,
  ): String {
    return quote(member.key) + valueSeparator + renderValue(member.value, separator, valueSeparator)
  }

  private fun renderValue(
    value: JsonSpan,
    separator: String,
    valueSeparator: String,
  ): String {
    return when (value) {
      is JsonScalarSpan -> quote(value.text!!)
      is JsonObjectSpan -> renderObject(value, separator, valueSeparator)
      is JsonArraySpan ->
        value.items
          .dropLastWhile { countLeaves(it) == 0 }
          .joinToString(",", "[", "]") { renderItem(it, separator, valueSeparator) }
    }
  }

  /** An empty item is written as null, because leaving it out would move the items after it. */
  private fun renderItem(
    item: JsonSpan,
    separator: String,
    valueSeparator: String,
  ): String {
    if (countLeaves(item) == 0) return "null"
    return renderValue(item, separator, valueSeparator)
  }

  private fun renderObject(
    value: JsonObjectSpan,
    separator: String,
    valueSeparator: String,
  ): String {
    val childSeparator = childSeparator(separator)
    val members =
      value.members
        .filter { countLeaves(it.value) > 0 }
        .joinToString(",") { childSeparator + renderMember(it, childSeparator, valueSeparator) }
    return "{$members$separator}"
  }

  private fun childSeparator(separator: String): String {
    if ('\n' !in separator) return separator
    return separator + indentUnit
  }

  private fun countLeaves(value: JsonSpan): Int {
    return when (value) {
      is JsonScalarSpan -> countScalar(value)
      is JsonObjectSpan -> value.members.sumOf { countLeaves(it.value) }
      is JsonArraySpan -> value.items.sumOf { countLeaves(it) }
    }
  }

  private fun countScalar(value: JsonScalarSpan): Int {
    if (value.text.isNullOrEmpty()) return 0
    return 1
  }

  private fun whitespaceBefore(offset: Int): String {
    var start = offset
    while (start > 0 && text[start - 1] in JsonSpanParser.WHITESPACE) start--
    return text.substring(start, offset)
  }

  private fun lineIndentAt(offset: Int): String {
    val lineStart = text.lastIndexOf('\n', offset - 1) + 1
    var end = lineStart
    while (end < text.length && text[end] in INDENT_CHARS) end++
    return text.substring(lineStart, end)
  }

  private fun detectLineEnding(): String {
    if ("\r\n" in text) return "\r\n"
    return "\n"
  }

  private fun detectIndentUnit(root: JsonObjectSpan): String {
    val first = root.members.firstOrNull() ?: return DEFAULT_INDENT
    val indent = whitespaceBefore(first.keyStart).substringAfterLast('\n', "")
    if (indent.isEmpty()) return DEFAULT_INDENT
    return indent
  }

  private fun quote(value: String): String {
    val result = StringBuilder("\"")
    value.forEach { char ->
      when {
        char == '"' -> result.append("\\\"")
        char == '\\' -> result.append("\\\\")
        char == '\n' -> result.append("\\n")
        char == '\r' -> result.append("\\r")
        char == '\t' -> result.append("\\t")
        char < ' ' -> result.append("\\u%04x".format(char.code))
        else -> result.append(char)
      }
    }
    return result.append('"').toString()
  }

  private fun conflict() = JsonPatchException(JsonPatchException.Reason.STRUCTURE_CONFLICT)

  companion object {
    private const val DEFAULT_INDENT = "  "
    private const val DEFAULT_VALUE_SEPARATOR = ": "
    private const val INDENT_CHARS = " \t"
  }
}
