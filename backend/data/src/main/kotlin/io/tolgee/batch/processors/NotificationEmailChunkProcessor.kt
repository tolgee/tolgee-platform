package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.request.NotificationEmailRequest
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.service.notification.comment.CommentEmailSender
import io.tolgee.service.notification.summary.SummaryEmailSender
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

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
    chunk.forEach {
      when (it.commentId) {
        null -> summaryEmailSender.send(it.userId)
        else -> commentEmailSender.send(it)
      }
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
}
