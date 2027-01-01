package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.JobCharacter
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.data.BatchTranslationTargetItem
import io.tolgee.batch.data.TranslationTargetProduct
import io.tolgee.batch.request.MachineTranslationRequest
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.batch.params.MachineTranslationJobParams
import io.tolgee.service.security.SecurityService
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class MachineTranslationChunkProcessor(
  private val genericAutoTranslationChunkProcessor: GenericAutoTranslationChunkProcessor,
  private val tolgeeProperties: TolgeeProperties,
  private val securityService: SecurityService,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<MachineTranslationRequest, MachineTranslationJobParams, BatchTranslationTargetItem>(
    objectMapper,
  ) {
  private val batchProperties get() = tolgeeProperties.batch

  override fun process(
    job: BatchJobDto,
    chunk: List<BatchTranslationTargetItem>,
    coroutineContext: CoroutineContext,
  ) {
    genericAutoTranslationChunkProcessor.process(
      job,
      chunk,
      coroutineContext,
      useMachineTranslation = true,
      useTranslationMemory = false,
      protectedReviewedLanguageIds = getParams(job).protectedReviewedLanguageIds,
    )
  }

  override fun getParamsType(): Class<MachineTranslationJobParams> {
    return MachineTranslationJobParams::class.java
  }

  override fun getTarget(data: MachineTranslationRequest): List<BatchTranslationTargetItem> {
    return TranslationTargetProduct(data.keyIds, data.targetLanguageIds)
  }

  override fun getMaxPerJobConcurrency(): Int {
    return batchProperties.maxPerMtJobConcurrency
  }

  override fun getJobCharacter(
    request: MachineTranslationRequest,
    projectId: Long?,
  ): JobCharacter {
    return JobCharacter.SLOW
  }

  override fun getChunkSize(
    request: MachineTranslationRequest,
    projectId: Long?,
  ): Int {
    return 5
  }

  override fun getTargetItemType(): Class<BatchTranslationTargetItem> {
    return BatchTranslationTargetItem::class.java
  }

  override fun getParams(data: MachineTranslationRequest): MachineTranslationJobParams {
    return MachineTranslationJobParams().apply {
      this.targetLanguageIds = data.targetLanguageIds
      this.protectedReviewedLanguageIds =
        securityService.getLanguageIdsWhereUserCannotEditReviewed(data.targetLanguageIds)
    }
  }
}
