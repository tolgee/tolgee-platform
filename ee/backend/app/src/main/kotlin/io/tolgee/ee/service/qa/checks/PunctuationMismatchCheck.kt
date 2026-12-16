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

    val textTrimmed = withoutTrailingInvisibleChars(text)

    val basePunct = trailingPunctuation(withoutTrailingInvisibleChars(base), baseLanguageTag)
    val textPunct = trailingPunctuation(textTrimmed, languageTag)

    val expectedAscii = basePunct?.let { toAsciiPunctuation(it, baseLanguageTag) }
    val textAscii = textPunct?.let { toAsciiPunctuation(it, languageTag) }
    val expected = expectedAscii?.let { localizePunctuation(it, languageTag) }

    if (expectedAscii == textAscii) {
      val baseUsedEllipsisChar = basePunct?.all { it == ELLIPSIS_CHAR } == true
      val differentEllipsisForm = expectedAscii == ELLIPSIS && baseUsedEllipsisChar && textPunct != expected
      if (!differentEllipsisForm) return emptyList()
    }

    val isAlreadyWrittenAsSuggested = expected == textPunct
    if (isAlreadyWrittenAsSuggested) return emptyList()

    val textEnd = textTrimmed.length
    return when {
      expected != null && textPunct == null -> {
        listOf(
          QaCheckResult(
            type = QaCheckType.PUNCTUATION_MISMATCH,
            message = QaIssueMessage.QA_PUNCTUATION_ADD,
            replacement = expected,
            positionStart = textEnd,
            positionEnd = textEnd,
            params = mapOf("punctuation" to expected),
          ),
        )
      }

      expected == null && textPunct != null -> {
        listOf(
          QaCheckResult(
            type = QaCheckType.PUNCTUATION_MISMATCH,
            message = QaIssueMessage.QA_PUNCTUATION_REMOVE,
            replacement = "",
            positionStart = textEnd - textPunct.length,
            positionEnd = textEnd,
            params = mapOf("punctuation" to textPunct),
          ),
        )
      }

      expected != null && textPunct != null -> {
        listOf(
          QaCheckResult(
            type = QaCheckType.PUNCTUATION_MISMATCH,
            message = QaIssueMessage.QA_PUNCTUATION_REPLACE,
            replacement = expected,
            positionStart = textEnd - textPunct.length,
            positionEnd = textEnd,
            params = mapOf("punctuation" to textPunct, "expected" to expected),
          ),
        )
      }

      else -> {
        emptyList()
      }
    }
  }

  companion object {
    private val PUNCTUATION_CHARS = setOf('.', ',', '!', '?', ':', ';')

    private const val ELLIPSIS_CHAR = '…'
    private const val ELLIPSIS = "…"
    private const val DOUBLE_ELLIPSIS = "……"
    private const val ELLIPSIS_DOTS = 3

    private const val GREEK = "el"
    private const val GREEK_QUESTION_MARK = '\u037E'

    private val ASCII_PUNCTUATION_EQUIVALENTS =
      mapOf(
        '。' to '.',
        '．' to '.',
        '｡' to '.',
        '۔' to '.',
        '।' to '.',
        '։' to '.',
        '።' to '.',
        '？' to '?',
        '؟' to '?',
        GREEK_QUESTION_MARK to '?',
        '！' to '!',
        '，' to ',',
        '、' to ',',
        '،' to ',',
        '：' to ':',
        '；' to ';',
        '؛' to ';',
      )

    private val CHINESE_PUNCTUATION = mapOf('.' to '。', ',' to '，', '?' to '？', '!' to '！', ':' to '：', ';' to '；')
    private val ARABIC_PUNCTUATION = mapOf('?' to '؟', ',' to '،', ';' to '؛')

    private val LOCALIZED_ELLIPSIS = mapOf("zh" to DOUBLE_ELLIPSIS, "ja" to DOUBLE_ELLIPSIS)

    private val LOCALIZED_PUNCTUATION =
      mapOf(
        "zh" to CHINESE_PUNCTUATION,
        "ja" to CHINESE_PUNCTUATION + (',' to '、'),
        "ar" to ARABIC_PUNCTUATION,
        "fa" to ARABIC_PUNCTUATION,
        "ur" to ARABIC_PUNCTUATION + ('.' to '۔'),
        GREEK to mapOf('?' to ';'),
      )

    private fun withoutTrailingInvisibleChars(text: String): String {
      return text.trimEnd { it.isWhitespace() || it.category == CharCategory.FORMAT }
    }

    fun trailingPunctuation(
      text: String,
      languageTag: String?,
    ): String? {
      if (text.isEmpty()) return null
      val ellipsisRun = text.takeLastWhile { it == ELLIPSIS_CHAR || it == '.' }
      if (ellipsisRun.any { it == ELLIPSIS_CHAR } || ellipsisRun.length >= ELLIPSIS_DOTS) return ellipsisRun
      val char = text.last()
      return char.toString().takeIf { toAsciiPunctuation(it, languageTag) != null }
    }

    /** Greek writes the question mark as `;`. */
    private fun toAsciiPunctuation(
      punctuation: String,
      languageTag: String?,
    ): String? {
      if (punctuation.isEmpty()) return null
      val isEllipsisChar = punctuation.any { it == ELLIPSIS_CHAR }
      if (isEllipsisChar && punctuation.all { it == ELLIPSIS_CHAR || it == '.' }) return ELLIPSIS
      if (punctuation.length >= ELLIPSIS_DOTS && punctuation.all { it == '.' }) return ELLIPSIS
      if (punctuation.length != 1) return null
      val char = punctuation[0]
      val ascii =
        if (char == ';' && languageOf(languageTag) == GREEK) {
          '?'
        } else {
          ASCII_PUNCTUATION_EQUIVALENTS[char] ?: char
        }
      return ascii.toString().takeIf { ascii in PUNCTUATION_CHARS }
    }

    private fun localizePunctuation(
      ascii: String,
      languageTag: String,
    ): String {
      val language = languageOf(languageTag)
      if (ascii == ELLIPSIS) return LOCALIZED_ELLIPSIS[language] ?: ELLIPSIS
      val asciiChar = ascii.single()
      return (LOCALIZED_PUNCTUATION[language]?.get(asciiChar) ?: asciiChar).toString()
    }

    private fun languageOf(languageTag: String?): String? {
      return languageTag?.let(::languageCodeOf)
    }
  }
}
