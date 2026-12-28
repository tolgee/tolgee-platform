package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.ChunkItemFailedException
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.constants.Message
import io.tolgee.service.notification.NotificationEmails
import io.tolgee.service.notification.comment.CommentEmailSender
import io.tolgee.service.notification.summary.SummaryEmailSender
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random

@Component
class NotificationEmailChunkProcessor(
  private val summaryEmailSender: SummaryEmailSender,
  private val commentEmailSender: CommentEmailSender,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<NotificationEmailRequest, Any?, NotificationEmailTarget>(objectMapper) {
  override fun process(
    job: BatchJobDto,
    chunk: List<NotificationEmailTarget>,
    coroutineContext: CoroutineContext,
  ) {
    coroutineContext.ensureActive()
    chunk.forEach { sendRetryingLaterWhenTemporary(it) }
  }

  private fun sendRetryingLaterWhenTemporary(target: NotificationEmailTarget) {
    try {
      send(target)
    } catch (e: Exception) {
      val temporaryFailure = NotificationEmails.findTemporaryFailure(e) ?: throw e
      throw ChunkItemFailedException(
        Message.EMAIL_SENDING_TEMPORARILY_FAILED,
        // Retries are counted per root cause class, so the SMTP error must not become the root cause.
        cause = TemporaryEmailFailure().apply { addSuppressed(temporaryFailure) },
        delayInMs = waveSpreadingFirstWaitMs(),
        increaseFactor = 2,
        maxRetries = TEMPORARY_FAILURE_MAX_RETRIES,
      )
    }
  }

  private fun waveSpreadingFirstWaitMs() = Random.nextInt(MIN_FIRST_RETRY_WAIT_MS, MAX_FIRST_RETRY_WAIT_MS + 1)

  private fun send(target: NotificationEmailTarget) {
    when {
      target.isSummary -> summaryEmailSender.send(target.userId)
      else -> commentEmailSender.send(target)
    }
  }

  override fun getTarget(data: NotificationEmailRequest): List<NotificationEmailTarget> = data.targets

  override fun getParams(data: NotificationEmailRequest): Any? = null

  override fun getParamsType(): Class<Any?>? = null

  override fun getTargetItemType(): Class<NotificationEmailTarget> = NotificationEmailTarget::class.java

  /** One email per chunk: a retry after a stopped node sends at most one email twice. */
  override fun getChunkSize(
    request: NotificationEmailRequest,
    projectId: Long?,
  ): Int = 1

  private class TemporaryEmailFailure : RuntimeException("The SMTP server refused the email for now")

  companion object {
    private const val MIN_FIRST_RETRY_WAIT_MS = 1000
    private const val MAX_FIRST_RETRY_WAIT_MS = 5000
    private const val TEMPORARY_FAILURE_MAX_RETRIES = 8
  }
}
