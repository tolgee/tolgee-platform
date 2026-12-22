package io.tolgee.formats.docx

/**
 * Splits a translated segment into text, the paragraph's known tags and locked placeholders, undoing ICU
 * apostrophe escaping in text the same way as [io.tolgee.formats.escaping.IcuUnescaper].
 * Tags and placeholders the paragraph does not have are dropped (a paired tag keeps its inner text), unless the
 * same markup is literal text in [sourceText].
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
    sourceText: String,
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
      val markup = markupAt(input, i, tags, codes, sourceText)
      if (markup == null) {
        text.append(char)
        i++
        continue
      }
      markup.first?.let {
        flush()
        tokens += it
      }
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
    sourceText: String,
  ): Pair<Token?, Int>? {
    if (input[index] != '<' && input[index] != '{') return null
    val match = MARKUP.matchAt(input, index) ?: return null
    val end = match.range.last + 1
    val codeName = match.groupValues[3]
    val tagName = match.groupValues[2]
    if (codeName !in codes && tagName !in tags) {
      if (match.value in sourceText) return null
      return null to end
    }
    if (codeName.isNotEmpty()) return Token.Code(codeName) to end
    if (match.groupValues[1] == "/") return Token.Close(tagName) to end
    return Token.Open(tagName) to end
  }
}
