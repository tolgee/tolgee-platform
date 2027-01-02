package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.data.BatchTranslationTargetItem
import io.tolgee.batch.data.TranslationTargetProduct
import io.tolgee.batch.request.PreTranslationByTmRequest
import io.tolgee.model.batch.params.PreTranslationByTmJobParams
import io.tolgee.service.security.SecurityService
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class PreTranslationByTmChunkProcessor(
  private val genericAutoTranslationChunkProcessor: GenericAutoTranslationChunkProcessor,
  private val securityService: SecurityService,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<PreTranslationByTmRequest, PreTranslationByTmJobParams, BatchTranslationTargetItem>(
    objectMapper,
  ) {
  override fun process(
    job: BatchJobDto,
    chunk: List<BatchTranslationTargetItem>,
    coroutineContext: CoroutineContext,
  ) {
    genericAutoTranslationChunkProcessor.process(
      job,
      chunk,
      coroutineContext,
      useTranslationMemory = true,
      useMachineTranslation = false,
      protectedReviewedLanguageIds = getParams(job).protectedReviewedLanguageIds,
    )
  }

  override fun getTargetItemType(): Class<BatchTranslationTargetItem> {
    return BatchTranslationTargetItem::class.java
  }

  override fun getTarget(data: PreTranslationByTmRequest): List<BatchTranslationTargetItem> {
    return TranslationTargetProduct(data.keyIds, data.targetLanguageIds)
  }

  override fun getParamsType(): Class<PreTranslationByTmJobParams> {
    return PreTranslationByTmJobParams::class.java
  }

  override fun getChunkSize(
    request: PreTranslationByTmRequest,
    projectId: Long?,
  ): Int {
    return 10
  }

  override fun getParams(data: PreTranslationByTmRequest): PreTranslationByTmJobParams {
    return PreTranslationByTmJobParams().apply {
      this.targetLanguageIds = data.targetLanguageIds
      this.protectedReviewedLanguageIds =
        securityService.getLanguageIdsWhereUserCannotEditReviewed(data.targetLanguageIds)
    }
  }
}
