package io.tolgee.batch

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.instrumentation.annotations.WithSpan
import io.sentry.Sentry
import io.tolgee.Metrics
import io.tolgee.activity.ActivityHolder
import io.tolgee.batch.data.BatchJobDto
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.data.ExecutionQueueItem
import io.tolgee.batch.data.QueueEventType
import io.tolgee.batch.events.JobQueueItemsEvent
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.SavePointManager
import io.tolgee.component.UsingRedisProvider
import io.tolgee.constants.Message
import io.tolgee.model.batch.BatchJobChunkExecution
import io.tolgee.model.batch.BatchJobChunkExecutionStatus
import io.tolgee.pubSub.RedisPubSubReceiverConfiguration
import io.tolgee.service.project.ProjectService
import io.tolgee.tracing.TolgeeTracingContext
import io.tolgee.util.Logging
import io.tolgee.util.addSeconds
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.hibernate.Timeouts
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Lazy
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.UnexpectedRollbackException
import tools.jackson.databind.ObjectMapper
import java.util.concurrent.CancellationException
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.coroutineContext

@Service
class BatchJobActionService(
  private val entityManager: EntityManager,
  private val transactionManager: PlatformTransactionManager,
  private val applicationContext: ApplicationContext,
  private val usingRedisProvider: UsingRedisProvider,
  @Lazy
  private val progressManager: ProgressManager,
  private val batchJobChunkExecutionQueue: BatchJobChunkExecutionQueue,
  @Lazy
  private val redisTemplate: StringRedisTemplate,
  private val savePointManager: SavePointManager,
  private val currentDateProvider: CurrentDateProvider,
  private val activityHolder: ActivityHolder,
  private val metrics: Metrics,
  private val tracingContext: TolgeeTracingContext,
  @Lazy
  private val projectService: ProjectService,
  private val objectMapper: ObjectMapper,
) : Logging {
  /**
   * Counted per chunk, because populateQueue can queue a fresh item, with no retries counted, for
   * a chunk which is just being processed.
   *
   * shortcut: a chunk finished by another node leaves its entry here until restart, add expiration
   * if management errors ever get frequent.
   */
  private val managementErrorRetrials = ConcurrentHashMap<Long, Int>()

  @WithSpan
  suspend fun handleItem(
    executionItem: ExecutionQueueItem,
    batchJobDto: BatchJobDto,
  ) {
    // Set tracing context for this batch job execution.
    // This adds project/org context to all spans within this coroutine.
    // Note: We look up organizationId here rather than caching in BatchJobDto to avoid
    // eager loading the Project->Organization relationship at DTO creation time.
    val organizationId =
      batchJobDto.projectId?.let {
        projectService.findDto(it)?.organizationOwnerId
      }
    tracingContext.setContext(batchJobDto.projectId, organizationId)

    // Add batch job specific attributes to the current span
    // Note: project/org context is already set via tracingContext.setContext() above
    val span = Span.current()
    span.setAttribute("batch.job.id", batchJobDto.id)
    span.setAttribute("batch.job.type", batchJobDto.type.name)
    span.setAttribute("batch.chunk.execution.id", executionItem.chunkExecutionId)

    val coroutineContext = coroutineContext
    var retryExecution: BatchJobChunkExecution? = null
    try {
      val execution =
        catchingExceptions(executionItem) {
          executeInNewTransaction(transactionManager) { transactionStatus ->

            val lockedExecution =
              getPendingUnlockedExecutionItem(executionItem)
                ?: return@executeInNewTransaction null

            publishRemoveConsuming(executionItem)

            progressManager.handleJobRunning(batchJobDto)

            logger.debug("Job ${batchJobDto.id}: 🟡 Processing chunk ${lockedExecution.id}")
            val savepoint = savePointManager.setSavepoint()
            val util = ChunkProcessingUtil(lockedExecution, applicationContext, coroutineContext, batchJobDto)
            util.processChunk()

            if (transactionStatus.isRollbackOnly) {
              logger.debug("Job ${batchJobDto.id}: 🛑 Rollbacking chunk ${lockedExecution.id}")
              savePointManager.rollbackSavepoint(savepoint)
              // we have rolled back the transaction, so no targets were actually successfull
              lockedExecution.successTargets = listOf()
              entityManager.clear()
              rollbackActivity()
            }

            progressManager.handleProgress(lockedExecution, batchJobDto)
            entityManager.persist(entityManager.merge(lockedExecution))

            if (lockedExecution.retry) {
              retryExecution = util.retryExecution
              entityManager.persist(util.retryExecution)
              entityManager.flush()
            }

            logger.debug("Job ${batchJobDto.id}: ✅ Processed chunk ${lockedExecution.id}")
            return@executeInNewTransaction lockedExecution
          }
        }
      execution?.let {
        logger.debug("Job: ${it.batchJob.id} - Handling execution committed ${it.id} (standard flow)")
        progressManager.handleChunkCompletedCommitted(it, batchJobDto = batchJobDto)
      }
      addRetryExecutionToQueue(retryExecution, jobCharacter = executionItem.jobCharacter, jobType = batchJobDto.type)
    } catch (e: Throwable) {
      when (e) {
        is CancellationException -> {
          // Coroutine was cancelled - don't record as span error (expected control flow)
          logger.debug(
            "Job ${executionItem.jobId}: ⚠️ Chunk ${executionItem.chunkExecutionId} was cancelled",
          )
          handleCancelledExecution(executionItem)
        }

        is UnexpectedRollbackException -> {
          recordSpanError(span, e)
          logger.debug(
            "Job ${executionItem.jobId}: ⚠️ Chunk ${executionItem.chunkExecutionId}" +
              " thrown UnexpectedRollbackException",
          )
        }

        else -> {
          recordSpanError(span, e)
          logger.error("Job ${executionItem.jobId}: ⚠️ Chunk ${executionItem.chunkExecutionId} thrown error", e)
          Sentry.captureException(e)
        }
      }
    }
  }

  private fun handleCancelledExecution(executionItem: ExecutionQueueItem) {
    try {
      val execution =
        executeInNewTransaction(transactionManager) {
          val exec = entityManager.find(BatchJobChunkExecution::class.java, executionItem.chunkExecutionId)
          if (exec != null && !exec.status.completed) {
            exec.status = BatchJobChunkExecutionStatus.CANCELLED
            entityManager.persist(exec)
            progressManager.handleProgress(exec)
          }
          exec
        }
      execution?.let {
        // Always call handleChunkCompletedCommitted — if the coroutine was cancelled after the
        // chunk's transaction committed but before handleChunkCompletedCommitted ran in the normal
        // flow, the committed count would be permanently stuck and the job cache, project lock,
        // and Redis state would never be cleaned up. The idempotency guard inside
        // handleChunkCompletedCommitted prevents double-counting when it was already called.
        progressManager.handleChunkCompletedCommitted(it)
      }
    } catch (e: Exception) {
      logger.warn("Failed to handle cancelled execution ${executionItem.chunkExecutionId}", e)
    }
  }

  private fun rollbackActivity() {
    activityHolder.modifiedEntities.clear()
    activityHolder.activityRevision.describingRelations.clear()
  }

  private fun recordSpanError(
    span: Span,
    e: Throwable,
  ) {
    span.recordException(e)
    span.setStatus(StatusCode.ERROR)
  }

  private fun getPendingUnlockedExecutionItem(executionItem: ExecutionQueueItem): BatchJobChunkExecution? {
    val lockedExecution = getExecutionIfCanAcquireLockInDb(executionItem.chunkExecutionId)

    if (lockedExecution == null) {
      metrics.batchJobManagementItemAlreadyLockedCounter.increment()
      logger.debug("⚠️ Chunk ${executionItem.chunkExecutionId} (job: ${executionItem.jobId}) is locked, skipping")
      progressManager.finalizeIfCompleted(executionItem.jobId)
      return null
    }
    if (lockedExecution.status != BatchJobChunkExecutionStatus.PENDING) {
      logger.debug("⚠️ Chunk ${executionItem.chunkExecutionId} (job: ${executionItem.jobId}) is not pending, skipping")
      progressManager.finalizeIfCompleted(executionItem.jobId)
      return null
    }

    return lockedExecution
  }

  private fun addRetryExecutionToQueue(
    retryExecution: BatchJobChunkExecution?,
    jobCharacter: JobCharacter,
    jobType: BatchJobType,
  ) {
    retryExecution?.let {
      batchJobChunkExecutionQueue.addToQueue(it, jobCharacter, jobType)
      logger.debug("Job ${it.batchJob.id}: Added chunk ${it.id} for re-trial")
    }
  }

  private inline fun <reified T> catchingExceptions(
    executionItem: ExecutionQueueItem,
    fn: () -> T,
  ): T? {
    val chunkExecutionId = executionItem.chunkExecutionId
    if (managementErrorRetrials.getOrDefault(chunkExecutionId, 0) > MAX_MANAGEMENT_ERROR_RETRIALS) return null
    return try {
      fn()?.also { managementErrorRetrials.remove(chunkExecutionId) }
    } catch (e: Throwable) {
      executionItem.managementErrorRetrials =
        managementErrorRetrials.compute(chunkExecutionId) { _, counted ->
          maxOf(counted ?: 0, executionItem.managementErrorRetrials) + 1
        }!!
      logger.error("Error processing chunk ${executionItem.chunkExecutionId}", e)
      Sentry.captureException(e)
      if (executionItem.managementErrorRetrials > MAX_MANAGEMENT_ERROR_RETRIALS) {
        logger.error("Chunk $chunkExecutionId failed $MAX_MANAGEMENT_ERROR_RETRIALS times, failing...")
        try {
          failExecution(chunkExecutionId, e)
        } finally {
          managementErrorRetrials.remove(chunkExecutionId)
        }
        metrics.batchJobManagementTotalFailureFailedCounter.increment()
        return null
      }
      metrics.batchJobManagementFailureWithRetryCounter.increment()
      executionItem.executeAfter = currentDateProvider.date.addSeconds(2).time
      batchJobChunkExecutionQueue.addItemsToQueue(listOf(executionItem))
      null
    }
  }

  private fun failExecution(
    chunkExecutionId: Long,
    e: Throwable,
  ) {
    val execution =
      executeInNewTransaction(transactionManager) {
        val execution =
          entityManager.find(BatchJobChunkExecution::class.java, chunkExecutionId, LockModeType.PESSIMISTIC_WRITE)
        // two attempts can reach the retry limit, but the completed chunk must be counted only once
        if (execution.status.completed) return@executeInNewTransaction null
        execution.status = BatchJobChunkExecutionStatus.FAILED
        execution.errorMessage = Message.EXECUTION_FAILED_ON_MANAGEMENT_ERROR
        execution.stackTrace = e.stackTraceToString()
        execution.errorKey = "management_error"
        entityManager.persist(execution)
        execution
      } ?: return
    executeInNewTransaction(transactionManager) {
      progressManager.handleProgress(execution)
    }
    progressManager.handleChunkCompletedCommitted(execution)
  }

  fun publishRemoveConsuming(item: ExecutionQueueItem) {
    if (usingRedisProvider.areWeUsingRedis) {
      val message =
        objectMapper
          .writeValueAsString(JobQueueItemsEvent(listOf(item), QueueEventType.REMOVE))
      redisTemplate.convertAndSend(RedisPubSubReceiverConfiguration.JOB_QUEUE_TOPIC, message)
    }
  }

  @WithSpan
  private fun getExecutionIfCanAcquireLockInDb(id: Long): BatchJobChunkExecution? {
    entityManager.createNativeQuery("""SET enable_seqscan=off""")
    return entityManager
      .createQuery(
        """
        from BatchJobChunkExecution bjce
        where bjce.id = :id
        """.trimIndent(),
        BatchJobChunkExecution::class.java,
      ).setParameter("id", id)
      .setLockMode(LockModeType.PESSIMISTIC_WRITE)
      .setHint(
        "jakarta.persistence.lock.timeout",
        Timeouts.SKIP_LOCKED_MILLI,
      ).resultList
      .singleOrNull()
  }

  companion object {
    private const val MAX_MANAGEMENT_ERROR_RETRIALS = 10
  }
}
