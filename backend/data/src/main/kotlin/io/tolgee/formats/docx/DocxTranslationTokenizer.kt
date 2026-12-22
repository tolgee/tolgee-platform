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

  private sealed interface Markup {
    data object NotMarkup : Markup

    data class Dropped(
      val end: Int,
    ) : Markup

    data class Found(
      val token: Token,
      val end: Int,
    ) : Markup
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
      when (val markup = markupAt(input, i, tags, codes, sourceText)) {
        Markup.NotMarkup -> {
          text.append(char)
          i++
        }
        is Markup.Dropped -> i = markup.end
        is Markup.Found -> {
          flush()
          tokens += markup.token
          i = markup.end
        }
      }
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
  ): Markup {
    if (input[index] != '<' && input[index] != '{') return Markup.NotMarkup
    val match = MARKUP.matchAt(input, index) ?: return Markup.NotMarkup
    val end = match.range.last + 1
    val codeName = match.groupValues[3]
    val tagName = match.groupValues[2]
    if (codeName !in codes && tagName !in tags) {
      if (match.value in sourceText) return Markup.NotMarkup
      return Markup.Dropped(end)
    }
    if (codeName.isNotEmpty()) return Markup.Found(Token.Code(codeName), end)
    if (match.groupValues[1] == "/") return Markup.Found(Token.Close(tagName), end)
    return Markup.Found(Token.Open(tagName), end)
  }
}
