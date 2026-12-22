package io.tolgee.ee.api.v2.hateoas.model.document

import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.hateoas.batch.BatchJobModel
import io.tolgee.model.document.DocumentFormat
import io.tolgee.model.enums.TranslationState
import org.springframework.hateoas.RepresentationModel
import org.springframework.hateoas.server.core.Relation
import java.util.Date

@Relation(collectionRelation = "documents", itemRelation = "document")
class DocumentModel(
  val id: Long,
  val name: String,
  val format: DocumentFormat,
  @Schema(
    description =
      "Increments with every new version: an upload with this document's ID, or of a file with the same name",
  )
  val version: Int,
  val segmentCount: Int,
  @Schema(description = "Words in the base language")
  val wordCount: Int,
  @Schema(description = "Number of segments per language tag and translation state")
  val stateCounts: Map<String, Map<TranslationState, Int>>,
  val createdAt: Date?,
  val updatedAt: Date?,
) : RepresentationModel<DocumentModel>() {
  @Schema(description = "AI translation started by the upload; only in the upload response")
  var aiTranslationJob: BatchJobModel? = null

  @Schema(description = "Why the upload started no AI translation although it was on; only in the upload response")
  var autoTranslationSkippedReason: AutoTranslationSkippedReason? = null

  enum class AutoTranslationSkippedReason {
    NO_LANGUAGES,
    NO_PERMISSION,
    NO_LLM_PROVIDER,
  }
}
