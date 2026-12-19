package io.tolgee.formats.docx

/**
 * Splits a translated segment into text, the paragraph's known tags and locked placeholders, undoing ICU
 * apostrophe escaping in text the same way as [io.tolgee.formats.escaping.IcuUnescaper].
 * Unknown tags and placeholders stay literal text.
 */
object DocxTranslationTokenizer {
  sealed interface Token {
    data class Text(
      val text: String,
    ) : Token

    data class Open(
      val name: String,
    ) : Token

    data class Close(
      val name: String,
    ) : Token

    data class Code(
      val name: String,
    ) : Token
  }

  private val MARKUP = Regex("""<(/?)([a-z]+\d+)>|\{\s*([a-z]+\d+)\s*}""")

  fun tokenize(
    input: String,
    tags: Set<String>,
    codes: Set<String>,
  ): List<Token> {
    val tokens = mutableListOf<Token>()
    val text = StringBuilder()
    var quoted = false
    var i = 0

    fun flush() {
      if (text.isNotEmpty()) tokens += Token.Text(text.toString())
      text.clear()
    }

    while (i < input.length) {
      val char = input[i]
      val next = input.getOrNull(i + 1)
      if (char == '\'' && next == '\'') {
        text.append('\'')
        i += 2
        continue
      }
      if (quoted) {
        quoted = char != '\''
        if (quoted) text.append(char)
        i++
        continue
      }
      if (char == '\'' && (next == '{' || next == '}')) {
        quoted = true
        i++
        continue
      }
      val markup = markupAt(input, i, tags, codes)
      if (markup == null) {
        text.append(char)
        i++
        continue
      }
      flush()
      tokens += markup.first
      i = markup.second
    }
    flush()
    return tokens
  }

  private fun markupAt(
    input: String,
    index: Int,
    tags: Set<String>,
    codes: Set<String>,
  ): Pair<Token, Int>? {
    if (input[index] != '<' && input[index] != '{') return null
    val match = MARKUP.matchAt(input, index) ?: return null
    val end = match.range.last + 1
    val codeName = match.groupValues[3]
    if (codeName.isNotEmpty()) return codeName.takeIf { it in codes }?.let { Token.Code(it) to end }
    val tagName = match.groupValues[2].takeIf { it in tags } ?: return null
    if (match.groupValues[1] == "/") return Token.Close(tagName) to end
    return Token.Open(tagName) to end
  }
}
