package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.ProgressManager
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.request.ClearTranslationsRequest
import io.tolgee.model.batch.params.ClearTranslationsJobParams
import io.tolgee.service.security.SecurityService
import io.tolgee.service.translation.TranslationService
import jakarta.persistence.EntityManager
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class ClearTranslationsChunkProcessor(
  private val translationService: TranslationService,
  private val entityManager: EntityManager,
  private val progressManager: ProgressManager,
  private val securityService: SecurityService,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<ClearTranslationsRequest, ClearTranslationsJobParams, Long>(objectMapper) {
  override fun process(
    job: BatchJobDto,
    chunk: List<Long>,
    coroutineContext: CoroutineContext,
  ) {
    val subChunked = chunk.chunked(100)
    val params = getParams(job)
    subChunked.forEach { subChunk ->
      coroutineContext.ensureActive()
      translationService.clearBatch(subChunk, params.languageIds, params.protectedReviewedLanguageIds)
      entityManager.flush()
      progressManager.reportSingleChunkProgress(job.id, subChunk.size)
    }
  }

  override fun getParamsType(): Class<ClearTranslationsJobParams> {
    return ClearTranslationsJobParams::class.java
  }

  override fun getTargetItemType(): Class<Long> {
    return Long::class.java
  }

  override fun getTarget(data: ClearTranslationsRequest): List<Long> {
    return data.keyIds
  }

  override fun getParams(data: ClearTranslationsRequest): ClearTranslationsJobParams {
    return ClearTranslationsJobParams().apply {
      languageIds = data.languageIds
      protectedReviewedLanguageIds = securityService.getLanguageIdsWhereUserCannotEditReviewed(data.languageIds)
    }
  }

  override fun getChunkSize(
    request: ClearTranslationsRequest,
    projectId: Long?,
  ): Int = 5000
}
