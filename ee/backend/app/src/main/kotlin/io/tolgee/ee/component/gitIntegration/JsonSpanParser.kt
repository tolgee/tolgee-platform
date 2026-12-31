package io.tolgee.ee.component.gitIntegration

internal sealed class JsonSpan {
  abstract val start: Int

  /** Exclusive. */
  abstract val end: Int
}

internal class JsonObjectSpan(
  override val start: Int,
  override val end: Int,
  val members: List<JsonMemberSpan>,
) : JsonSpan()

internal class JsonMemberSpan(
  val keyStart: Int,
  val key: String,
  /** The text between the key and its value, for example `": "`. */
  val valueSeparator: String,
  val value: JsonSpan,
)

internal class JsonArraySpan(
  override val start: Int,
  override val end: Int,
  val items: List<JsonSpan>,
) : JsonSpan()

internal class JsonScalarSpan(
  override val start: Int,
  override val end: Int,
  /** The decoded string, or null for a number, a boolean and `null`. */
  val text: String?,
) : JsonSpan()

internal class JsonSpanParser(
  private val text: String,
) {
  private var index = 0

  fun parseDocument(): JsonSpan {
    if (text.startsWith(BOM)) index = 1
    skipWhitespace()
    val value = parseValue()
    skipWhitespace()
    if (index != text.length) throw invalid()
    return value
  }

  private fun parseValue(): JsonSpan {
    return when (peek()) {
      '{' -> parseObject()
      '[' -> parseArray()
      '"' -> parseStringScalar()
      else -> parseLiteral()
    }
  }

  private fun parseObject(): JsonObjectSpan {
    val start = index
    index++
    val members = mutableListOf<JsonMemberSpan>()
    skipWhitespace()
    if (peek() == '}') {
      index++
      return JsonObjectSpan(start, index, members)
    }
    while (true) {
      val keyStart = index
      if (peek() != '"') throw invalid()
      val key = parseString()
      val keyEnd = index
      skipWhitespace()
      expect(':')
      skipWhitespace()
      val valueSeparator = text.substring(keyEnd, index)
      members.add(JsonMemberSpan(keyStart, key, valueSeparator, parseValue()))
      skipWhitespace()
      if (peek() == '}') break
      expect(',')
      skipWhitespace()
    }
    index++
    return JsonObjectSpan(start, index, members)
  }

  private fun parseArray(): JsonArraySpan {
    val start = index
    index++
    val items = mutableListOf<JsonSpan>()
    skipWhitespace()
    if (peek() == ']') {
      index++
      return JsonArraySpan(start, index, items)
    }
    while (true) {
      items.add(parseValue())
      skipWhitespace()
      if (peek() == ']') break
      expect(',')
      skipWhitespace()
    }
    index++
    return JsonArraySpan(start, index, items)
  }

  private fun parseStringScalar(): JsonScalarSpan {
    val start = index
    val decoded = parseString()
    return JsonScalarSpan(start, index, decoded)
  }

  private fun parseString(): String {
    index++
    val result = StringBuilder()
    while (true) {
      val char = peek()
      index++
      when {
        char == '"' -> return result.toString()
        char == '\\' -> result.append(parseEscape())
        char < ' ' -> throw invalid()
        else -> result.append(char)
      }
    }
  }

  private fun parseEscape(): Char {
    val escaped = peek()
    index++
    return when (escaped) {
      '"', '\\', '/' -> escaped
      'b' -> '\b'
      'f' -> '\u000C'
      'n' -> '\n'
      'r' -> '\r'
      't' -> '\t'
      'u' -> parseUnicodeEscape()
      else -> throw invalid()
    }
  }

  private fun parseUnicodeEscape(): Char {
    if (index + 4 > text.length) throw invalid()
    val code = text.substring(index, index + 4).toIntOrNull(16) ?: throw invalid()
    index += 4
    return code.toChar()
  }

  private fun parseLiteral(): JsonScalarSpan {
    val start = index
    while (index < text.length && text[index] !in LITERAL_END) index++
    if (!LITERAL.matches(text.substring(start, index))) throw invalid()
    return JsonScalarSpan(start, index, null)
  }

  private fun skipWhitespace() {
    while (index < text.length && text[index] in WHITESPACE) index++
  }

  private fun expect(char: Char) {
    if (peek() != char) throw invalid()
    index++
  }

  /** Returns a character that no token starts with when the text has ended. */
  private fun peek(): Char {
    if (index >= text.length) return END
    return text[index]
  }

  private fun invalid() = JsonPatchException(JsonPatchException.Reason.INVALID_JSON)

  companion object {
    const val BOM = "\uFEFF"
    const val WHITESPACE = " \t\r\n"
    private const val END = '\u0000'
    private const val LITERAL_END = ",}] \t\r\n"
    private val LITERAL = Regex("""true|false|null|-?(0|[1-9]\d*)(\.\d+)?([eE][+-]?\d+)?""")
  }
}
