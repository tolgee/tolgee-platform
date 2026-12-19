package io.tolgee.model.batch.params

class DocumentAiTranslationJobParams {
  var documentId: Long = 0
  var targetLanguageIds: List<Long> = mutableListOf()
  var overwriteExisting: Boolean = false
}
