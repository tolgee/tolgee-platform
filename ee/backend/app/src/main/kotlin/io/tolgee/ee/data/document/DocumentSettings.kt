package io.tolgee.ee.data.document

import io.swagger.v3.oas.annotations.media.Schema

data class DocumentSettings(
  @Schema(
    description =
      "Start AI translation of the empty paragraphs after every upload. It is skipped when there is no " +
        "target language, the uploader may not batch machine translate, or no LLM provider is available; " +
        "the upload response then gives the reason in autoTranslationSkippedReason",
  )
  val autoTranslate: Boolean = true,
  @Schema(description = "Languages to translate uploaded documents to; all languages except the base when null")
  val autoTranslateLanguageIds: List<Long>? = null,
)
