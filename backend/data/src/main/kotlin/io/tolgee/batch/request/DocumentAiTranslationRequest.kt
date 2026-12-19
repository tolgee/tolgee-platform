package io.tolgee.batch.request

data class DocumentAiTranslationRequest(
  val documentId: Long,
  /** In document order. */
  val keyIds: List<Long>,
  val targetLanguageIds: List<Long>,
  val overwriteExisting: Boolean,
)
