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

    val expectedCanonical = basePunct?.let { canonicalPunctuation(it, baseLanguageTag) }
    val textCanonical = textPunct?.let { canonicalPunctuation(it, languageTag) }
    val expected = expectedCanonical?.let { localizePunctuation(it, languageTag) }

    val sourceWroteEllipsisChar = basePunct?.contains(ELLIPSIS_CHAR) == true
    if (expectedCanonical == textCanonical && !sourceWroteEllipsisChar) return emptyList()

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
      val dotRun = text.takeLastWhile { it == '.' || it == ELLIPSIS_CHAR }
      if (dotRun.isNotEmpty()) return dotRun
      val last = text.lastOrNull()?.toString() ?: return null
      return last.takeIf { canonicalPunctuation(it, languageTag) != null }
    }

    private fun canonicalPunctuation(
      punctuation: String,
      languageTag: String?,
    ): String? {
      if (ELLIPSIS_CHAR in punctuation || punctuation.length >= ELLIPSIS_DOTS) return ELLIPSIS
      if (punctuation == "..") return "."
      val char = punctuation.single()
      // Greek writes the question mark as `;`.
      if (char == ';' && languageOf(languageTag) == GREEK) return "?"
      val canonical = ASCII_PUNCTUATION_EQUIVALENTS[char] ?: char
      return canonical.toString().takeIf { canonical in PUNCTUATION_CHARS }
    }

    private fun localizePunctuation(
      canonical: String,
      languageTag: String,
    ): String {
      val language = languageOf(languageTag)
      if (canonical == ELLIPSIS) return LOCALIZED_ELLIPSIS[language] ?: ELLIPSIS
      val char = canonical.single()
      return (LOCALIZED_PUNCTUATION[language]?.get(char) ?: char).toString()
    }

    private fun languageOf(languageTag: String?): String? {
      return languageTag?.let(::languageCodeOf)
    }
  }
}
