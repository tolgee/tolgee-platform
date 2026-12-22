package io.tolgee.batch.request

data class DocumentAiTranslationRequest(
  val documentId: Long,
  val orderedKeyIds: List<Long>,
  val targetLanguageIds: List<Long>,
  val overwriteExisting: Boolean,
)
