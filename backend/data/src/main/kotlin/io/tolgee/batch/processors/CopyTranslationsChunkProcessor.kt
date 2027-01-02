package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.ProgressManager
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.request.CopyTranslationRequest
import io.tolgee.model.batch.params.CopyTranslationJobParams
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import jakarta.persistence.EntityManager
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class CopyTranslationsChunkProcessor(
  private val translationService: TranslationService,
  private val entityManager: EntityManager,
  private val progressManager: ProgressManager,
  private val securityService: SecurityService,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<CopyTranslationRequest, CopyTranslationJobParams, Long>(objectMapper) {
  override fun process(
    job: BatchJobDto,
    chunk: List<Long>,
    coroutineContext: CoroutineContext,
  ) {
    val subChunked = chunk.chunked(1000)
    val params = getParams(job)
    subChunked.forEach { subChunk ->
      coroutineContext.ensureActive()
      translationService.copyBatch(
        subChunk,
        params.sourceLanguageId,
        params.targetLanguageIds,
        params.protectedReviewedLanguageIds,
      )
      entityManager.flush()
      progressManager.reportSingleChunkProgress(job.id, subChunk.size)
    }
  }

  override fun getParamsType(): Class<CopyTranslationJobParams> {
    return CopyTranslationJobParams::class.java
  }

  override fun getTarget(data: CopyTranslationRequest): List<Long> {
    return data.keyIds
  }

  override fun getTargetItemType(): Class<Long> {
    return Long::class.java
  }

  override fun getParams(data: CopyTranslationRequest): CopyTranslationJobParams {
    return CopyTranslationJobParams().apply {
      sourceLanguageId = data.sourceLanguageId
      targetLanguageIds = data.targetLanguageIds
      protectedReviewedLanguageIds = securityService.getLanguageIdsWhereUserCannotEditReviewed(data.targetLanguageIds)
    }
  }

  override fun getChunkSize(
    request: CopyTranslationRequest,
    projectId: Long?,
  ): Int = 5000
}
