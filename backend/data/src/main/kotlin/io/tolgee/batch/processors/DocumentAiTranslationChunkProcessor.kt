package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.ChunkItemFailedException
import io.tolgee.batch.FailedDontRequeueException
import io.tolgee.batch.JobCharacter
import io.tolgee.batch.ProgressManager
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.findUserLimitMessage
import io.tolgee.batch.request.DocumentAiTranslationRequest
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.LlmContentFilterException
import io.tolgee.exceptions.LlmRateLimitedException
import io.tolgee.model.batch.params.DocumentAiTranslationJobParams
import io.tolgee.service.document.DocumentAiTranslationService
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class DocumentAiTranslationChunkProcessor(
  private val documentAiTranslationService: DocumentAiTranslationService,
  private val progressManager: ProgressManager,
  private val currentDateProvider: CurrentDateProvider,
  private val tolgeeProperties: TolgeeProperties,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<DocumentAiTranslationRequest, DocumentAiTranslationJobParams, Long>(objectMapper) {
  override fun process(
    job: BatchJobDto,
    chunk: List<Long>,
    coroutineContext: CoroutineContext,
  ) {
    coroutineContext.ensureActive()
    val invalid =
      try {
        documentAiTranslationService.translateChunk(job, chunk, coroutineContext).failedKeyIds
      } catch (e: LlmRateLimitedException) {
        throw ChunkItemFailedException(
          Message.LLM_RATE_LIMITED,
          listOf(),
          e,
          (e.retryAt - currentDateProvider.date.time).toInt(),
          increaseFactor = 1,
          maxRetries = -1,
        )
      } catch (e: LlmContentFilterException) {
        throw FailedDontRequeueException(Message.LLM_CONTENT_FILTER, listOf(), e)
      } catch (e: Throwable) {
        e.findUserLimitMessage()?.let { throw FailedDontRequeueException(it, listOf(), e) }
        throw e
      }
    coroutineContext.ensureActive()
    val successful = chunk.filter { it !in invalid }
    progressManager.reportSingleChunkProgress(job.id, successful.size)
    if (invalid.isEmpty()) return
    throw ChunkItemFailedException(
      Message.DOCUMENT_AI_TRANSLATION_INVALID_OUTPUT,
      successful,
      IllegalStateException("${invalid.size} paragraphs got no valid translation"),
      maxRetries = 0,
    )
  }

  override fun getTarget(data: DocumentAiTranslationRequest): List<Long> = data.orderedKeyIds

  override fun getParams(data: DocumentAiTranslationRequest): DocumentAiTranslationJobParams =
    DocumentAiTranslationJobParams().apply {
      documentId = data.documentId
      targetLanguageIds = data.targetLanguageIds
      overwriteExisting = data.overwriteExisting
    }

  override fun getParamsType(): Class<DocumentAiTranslationJobParams> = DocumentAiTranslationJobParams::class.java

  override fun getTargetItemType(): Class<Long> = Long::class.java

  override fun getMaxPerJobConcurrency(): Int = tolgeeProperties.batch.maxPerMtJobConcurrency

  override fun getChunkSize(
    request: DocumentAiTranslationRequest,
    projectId: Long?,
  ): Int = 60

  override fun getJobCharacter(
    request: DocumentAiTranslationRequest,
    projectId: Long?,
  ): JobCharacter = JobCharacter.SLOW
}
