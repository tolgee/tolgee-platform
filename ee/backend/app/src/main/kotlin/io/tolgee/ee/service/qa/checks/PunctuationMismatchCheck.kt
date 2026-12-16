package io.tolgee.ee.service.qa.checks

import io.tolgee.ee.service.qa.QaCheck
import io.tolgee.ee.service.qa.QaCheckParams
import io.tolgee.ee.service.qa.QaCheckResult
import io.tolgee.ee.service.qa.QaPluralCheckHelper
import io.tolgee.formats.languageCodeOf
import io.tolgee.model.enums.qa.QaCheckType
import io.tolgee.model.enums.qa.QaIssueMessage
import org.springframework.stereotype.Component

@Component
class PunctuationMismatchCheck : QaCheck {
  override val type: QaCheckType = QaCheckType.PUNCTUATION_MISMATCH

  override fun check(params: QaCheckParams): List<QaCheckResult> {
    return QaPluralCheckHelper.runPerVariant(params) { text, baseText, _ ->
      checkVariant(text, baseText, params.baseLanguageTag, params.languageTag)
    }
  }

  private fun checkVariant(
    text: String,
    baseText: String?,
    baseLanguageTag: String?,
    languageTag: String,
  ): List<QaCheckResult> {
    val base = baseText ?: return emptyList()
    if (base.isBlank()) return emptyList()
    if (text.isBlank()) return emptyList()

    val baseLanguage = languageOf(baseLanguageTag)
    val language = languageOf(languageTag)

    val baseMarks =
      splitIntoTokens(trailingRun(withoutTrailingQuotes(base), baseLanguage)).mapNotNull { markOf(it, baseLanguage) }
    val textTrimmed = withoutTrailingInvisibleChars(text)
    val textBeforeQuotes = withoutTrailingQuotes(textTrimmed)
    val textRun = trailingRun(textBeforeQuotes, language)
    val textTokens = splitIntoTokens(textRun)

    if (matches(baseMarks, textTokens, language)) return emptyList()
    if (language == THAI && textTokens.isEmpty() && baseMarks == listOf(Mark.FULL_STOP)) return emptyList()

    val expected = baseMarks.joinToString("") { localizedForm(it, language) }
    val runEnd = textBeforeQuotes.length
    val runStart = runEnd - textRun.length

    if (textRun.isEmpty()) {
      return listOf(
        QaCheckResult(
          type = QaCheckType.PUNCTUATION_MISMATCH,
          message = QaIssueMessage.QA_PUNCTUATION_ADD,
          replacement = expected,
          positionStart = textTrimmed.length,
          positionEnd = textTrimmed.length,
          params = mapOf("punctuation" to expected),
        ),
      )
    }

    if (baseMarks.isEmpty()) {
      return listOf(
        QaCheckResult(
          type = QaCheckType.PUNCTUATION_MISMATCH,
          message = QaIssueMessage.QA_PUNCTUATION_REMOVE,
          replacement = "",
          positionStart = runStart,
          positionEnd = runEnd,
          params = mapOf("punctuation" to textRun),
        ),
      )
    }

    return listOf(
      QaCheckResult(
        type = QaCheckType.PUNCTUATION_MISMATCH,
        message = QaIssueMessage.QA_PUNCTUATION_REPLACE,
        replacement = expected,
        positionStart = runStart,
        positionEnd = runEnd,
        params = mapOf("punctuation" to textRun, "expected" to expected),
      ),
    )
  }

  private enum class Mark(
    val ascii: String,
  ) {
    FULL_STOP("."),
    ELLIPSIS("…"),
    THREE_DOTS("..."),
    QUESTION("?"),
    EXCLAMATION("!"),
    COMMA(","),
    COLON(":"),
    SEMICOLON(";"),
  }

  companion object {
    private const val ELLIPSIS_CHAR = '…'
    private const val DOUBLE_ELLIPSIS = "……"
    private const val ELLIPSIS_DOTS = 3

    private const val GREEK = "el"
    private const val THAI = "th"
    private const val GREEK_QUESTION_MARK = '\u037E'
    private const val GREEK_ANO_TELEIA = '\u0387'
    private val GREEK_SEMICOLONS = setOf(GREEK_ANO_TELEIA, '\u00B7')

    private val CLOSING_QUOTES = setOf('"', '\'', '”', '’', '“', '‘', '»', '«', '」', '』')

    private val ASCII_PUNCTUATION_EQUIVALENTS =
      mapOf(
        '。' to '.',
        '．' to '.',
        '｡' to '.',
        '۔' to '.',
        '\u0964' to '.',
        '\u0589' to '.',
        '\u1362' to '.',
        '\u17D4' to '.',
        '\u104B' to '.',
        '？' to '?',
        '؟' to '?',
        GREEK_QUESTION_MARK to '?',
        '！' to '!',
        '，' to ',',
        '、' to ',',
        '،' to ',',
        '\u1363' to ',',
        '\u104A' to ',',
        '：' to ':',
        '；' to ';',
        '؛' to ';',
        '\u1364' to ';',
      )

    private val CHINESE_PUNCTUATION = mapOf('.' to '。', ',' to '，', '?' to '？', '!' to '！', ':' to '：', ';' to '；')
    private val ARABIC_PUNCTUATION = mapOf('?' to '؟', ',' to '،', ';' to '؛')
    private val DANDA_PUNCTUATION = mapOf('.' to '\u0964')

    private val DOUBLE_ELLIPSIS_LANGUAGES = setOf("zh", "ja", "yue")
    private val DOT_MARKS = setOf(Mark.ELLIPSIS, Mark.THREE_DOTS)

    private val LOCALIZED_PUNCTUATION =
      mapOf(
        "zh" to CHINESE_PUNCTUATION,
        "yue" to CHINESE_PUNCTUATION,
        "ja" to CHINESE_PUNCTUATION + (',' to '、'),
        "ar" to ARABIC_PUNCTUATION,
        "fa" to ARABIC_PUNCTUATION,
        "ckb" to ARABIC_PUNCTUATION,
        "ps" to ARABIC_PUNCTUATION,
        "ur" to ARABIC_PUNCTUATION + ('.' to '۔'),
        "hi" to DANDA_PUNCTUATION,
        "bn" to DANDA_PUNCTUATION,
        "ne" to DANDA_PUNCTUATION,
        "hy" to mapOf('.' to '\u0589'),
        "am" to mapOf('.' to '\u1362', ',' to '\u1363', ';' to '\u1364'),
        "km" to mapOf('.' to '\u17D4'),
        "my" to mapOf('.' to '\u104B', ',' to '\u104A'),
        GREEK to mapOf('?' to ';', ';' to GREEK_ANO_TELEIA),
      )

    private fun withoutTrailingInvisibleChars(text: String): String {
      return text.trimEnd { it.isWhitespace() || it.category == CharCategory.FORMAT }
    }

    private fun withoutTrailingQuotes(text: String): String {
      return text.trimEnd { it.isWhitespace() || it.category == CharCategory.FORMAT || it in CLOSING_QUOTES }
    }

    private fun trailingRun(
      text: String,
      language: String?,
    ): String {
      return text.takeLastWhile { markOf(it.toString(), language) != null }
    }

    private fun splitIntoTokens(run: String): List<String> {
      val tokens = mutableListOf<String>()
      run.forEach { char ->
        val last = tokens.lastOrNull()
        if (last != null && isDotOrEllipsis(char) && isDotOrEllipsis(last.last())) {
          tokens[tokens.lastIndex] = last + char
          return@forEach
        }
        tokens.add(char.toString())
      }
      return tokens
    }

    private fun isDotOrEllipsis(char: Char): Boolean = char == '.' || char == ELLIPSIS_CHAR

    private fun markOf(
      token: String,
      language: String?,
    ): Mark? {
      if (ELLIPSIS_CHAR in token) return Mark.ELLIPSIS
      if (token.length >= ELLIPSIS_DOTS) return Mark.THREE_DOTS
      if (token == "..") return Mark.FULL_STOP
      val char = token.single()
      if (language == GREEK && char == ';') return Mark.QUESTION
      if (language == GREEK && char in GREEK_SEMICOLONS) return Mark.SEMICOLON
      val ascii = (ASCII_PUNCTUATION_EQUIVALENTS[char] ?: char).toString()
      return Mark.entries.find { it.ascii == ascii }
    }

    private fun matches(
      baseMarks: List<Mark>,
      textTokens: List<String>,
      language: String?,
    ): Boolean {
      if (baseMarks.size != textTokens.size) return false
      return baseMarks.zip(textTokens).all { (expected, token) -> tokenMatches(expected, token, language) }
    }

    private fun tokenMatches(
      expected: Mark,
      token: String,
      language: String?,
    ): Boolean {
      val mark = markOf(token, language)
      if (mark == expected) return true
      if (language == GREEK && token == ";" && expected == Mark.SEMICOLON) return true
      return language in DOUBLE_ELLIPSIS_LANGUAGES && mark in DOT_MARKS && expected in DOT_MARKS
    }

    private fun localizedForm(
      mark: Mark,
      language: String?,
    ): String {
      if (language in DOUBLE_ELLIPSIS_LANGUAGES && mark in DOT_MARKS) return DOUBLE_ELLIPSIS
      val char = mark.ascii.singleOrNull() ?: return mark.ascii
      return (LOCALIZED_PUNCTUATION[language]?.get(char) ?: char).toString()
    }

    private fun languageOf(languageTag: String?): String? {
      return languageTag?.let(::languageCodeOf)
    }
  }
}
