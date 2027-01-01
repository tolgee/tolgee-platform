package io.tolgee.model.batch.params

class MachineTranslationJobParams {
  var targetLanguageIds: List<Long> = mutableListOf()
  var protectedReviewedLanguageIds: List<Long> = listOf()
}
