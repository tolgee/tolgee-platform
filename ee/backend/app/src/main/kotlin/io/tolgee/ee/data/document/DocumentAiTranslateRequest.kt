package io.tolgee.ee.data.document

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotEmpty

data class DocumentAiTranslateRequest(
  @field:NotEmpty
  @Schema(description = "Tags of the languages to translate the document to")
  val languageTags: List<String> = listOf(),
  @Schema(description = "Paragraph keys to translate; all paragraphs of the document when omitted")
  val keyIds: List<Long>? = null,
  @Schema(description = "Also replace existing translations that are not reviewed")
  val overwriteExisting: Boolean = false,
)
