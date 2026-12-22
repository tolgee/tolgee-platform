package io.tolgee.batch.processors

import io.tolgee.batch.AbstractChunkProcessor
import io.tolgee.batch.JobCharacter
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.request.NotificationWorkRequest
import io.tolgee.service.notification.work.NotificationWorkRunner
import kotlinx.coroutines.ensureActive
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import kotlin.coroutines.CoroutineContext

@Component
class NotificationWorkChunkProcessor(
  private val notificationWorkRunner: NotificationWorkRunner,
  objectMapper: ObjectMapper,
) : AbstractChunkProcessor<NotificationWorkRequest, Any?, Long>(objectMapper) {
  override fun process(
    job: BatchJobDto,
    chunk: List<Long>,
    coroutineContext: CoroutineContext,
  ) {
    coroutineContext.ensureActive()
    chunk.forEach { notificationWorkRunner.run(it) }
  }

  override fun getTarget(data: NotificationWorkRequest): List<Long> = listOf(data.projectId)

  override fun getParams(data: NotificationWorkRequest): Any? = null

  override fun getParamsType(): Class<Any?>? = null

  override fun getTargetItemType(): Class<Long> = Long::class.java

  override fun getJobCharacter(
    request: NotificationWorkRequest,
    projectId: Long?,
  ): JobCharacter = JobCharacter.SLOW
}
