package io.tolgee.batch.processors

import io.tolgee.batch.MtProviderCatching
import io.tolgee.batch.ProgressManager
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.data.BatchTranslationTargetItem
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.model.enums.TranslationState
import io.tolgee.model.key.Key
import io.tolgee.service.PromptService
import io.tolgee.service.key.KeyService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.translation.AutoTranslationService
import io.tolgee.service.translation.TranslationService
import org.springframework.stereotype.Component
import kotlin.coroutines.CoroutineContext

@Component
class GenericAutoTranslationChunkProcessor(
  private val autoTranslationService: AutoTranslationService,
  private val keyService: KeyService,
  private val languageService: LanguageService,
  private val promptService: PromptService,
  private val mtProviderCatching: MtProviderCatching,
  private val progressManager: ProgressManager,
  private val translationService: TranslationService,
) {
  fun process(
    job: BatchJobDto,
    chunk: List<BatchTranslationTargetItem>,
    coroutineContext: CoroutineContext,
    useTranslationMemory: Boolean,
    useMachineTranslation: Boolean,
    protectedReviewedLanguageIds: List<Long>,
  ) {
    val keys = keyService.find(chunk.map { it.keyId }).associateBy { it.id }

    mtProviderCatching.iterateCatching(chunk, coroutineContext) { item ->
      val (keyId, languageId) = item
      val language = languageService.find(languageId, job.projectId!!) ?: return@iterateCatching
      val key = keys[keyId] ?: return@iterateCatching
      if (languageId in protectedReviewedLanguageIds && isReviewed(key, language)) {
        progressManager.reportSingleChunkProgress(job.id)
        return@iterateCatching
      }
      autoTranslationService.autoTranslateSync(
        key = key,
        forcedLanguageTags = listOf(language.tag),
        useTranslationMemory = useTranslationMemory,
        useMachineTranslation = useMachineTranslation,
        isBatch = true,
      )
      progressManager.reportSingleChunkProgress(job.id)
    }
  }

  private fun isReviewed(
    key: Key,
    language: LanguageDto,
  ): Boolean = translationService.find(key, language).orElse(null)?.state == TranslationState.REVIEWED
}
