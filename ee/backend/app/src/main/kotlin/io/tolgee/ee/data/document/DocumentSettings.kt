package io.tolgee.ee.data.document

import io.swagger.v3.oas.annotations.media.Schema

data class DocumentSettings(
  @Schema(description = "Start AI translation of the empty paragraphs after every upload")
  val autoTranslate: Boolean = true,
  @Schema(description = "Languages to translate uploaded documents to; all languages except the base when null")
  val autoTranslateLanguageIds: List<Long>? = null,
)
