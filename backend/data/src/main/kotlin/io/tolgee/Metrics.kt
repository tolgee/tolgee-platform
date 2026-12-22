package io.tolgee

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.DistributionSummary
import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.MultiGauge
import io.micrometer.core.instrument.Timer
import io.tolgee.util.StreamType
import org.springframework.stereotype.Component
import java.time.Duration

@Component
class Metrics(
  private val meterRegistry: MeterRegistry,
) {
  fun registerJobQueue(sizeProvider: () -> Int) {
    Gauge
      .builder("tolgee.batch.job.execution.queue.size", sizeProvider) { it().toDouble() }
      .description("Size of the queue of batch job executions")
      .register(meterRegistry)
  }

  fun registerNotificationBacklog(
    oldestPendingAgeSeconds: () -> Double,
    mostOverdueItemAgeSeconds: () -> Double,
    pendingRevisions: () -> Double,
  ) {
    Gauge
      .builder("tolgee.notifications.pending.revisions", pendingRevisions) { it() }
      .description("Changes that work notifications did not process yet")
      .strongReference(true)
      .register(meterRegistry)
    Gauge
      .builder("tolgee.notifications.pending.oldest.age.seconds", oldestPendingAgeSeconds) { it() }
      .description("Age of the oldest change that work notifications did not process yet")
      .strongReference(true)
      .register(meterRegistry)
    Gauge
      .builder("tolgee.notifications.items.overdue.max.age.seconds", mostOverdueItemAgeSeconds) { it() }
      .description("How long the most overdue waiting work notification item is past its recheck time")
      .strongReference(true)
      .register(meterRegistry)
  }

  fun notificationEmailCounter(
    kind: String,
    outcome: EmailOutcome,
  ): Counter =
    Counter
      .builder("tolgee.notifications.email")
      .description("Notification emails by kind and outcome")
      .tag("kind", kind)
      .tag("outcome", outcome.name.lowercase())
      .register(meterRegistry)

  fun workNotificationEndedCounter(reason: WorkEndReason): Counter =
    Counter
      .builder("tolgee.notifications.work.ended")
      .description("Work notifications ended by a click or by coming back after time away")
      .tag("reason", reason.name.lowercase())
      .register(meterRegistry)

  fun workNotificationDroppedCounter(stage: DropStage): Counter =
    Counter
      .builder("tolgee.notifications.work.dropped")
      .description("Pending revisions or items that failed and were dropped")
      .tag("stage", stage.name.lowercase())
      .register(meterRegistry)

  // ==========================================================================
  // Rate Limiting Metrics
  // ==========================================================================

  val rateLimitConnectionDropsCounter: Counter by lazy {
    Counter
      .builder("tolgee.ratelimit.connection_drops")
      .description("Number of connections dropped due to repeated rate limit violations")
      .register(meterRegistry)
  }

  // ==========================================================================
  // OAuth2 Metrics
  // ==========================================================================

  /**
   * Requests rejected without consuming the bucket because of contention on a single rate limit
   * bucket. Reasons: "concurrency_cap" (too many concurrent requests for the bucket),
   * "lock_timeout" (the bucket lock was not acquired within the configured wait time).
   */
  fun rateLimitConcurrencyRejectionsCounter(reason: String): Counter =
    Counter
      .builder("tolgee.ratelimit.concurrency_rejections")
      .description("Number of requests rejected due to contention on a single rate limit bucket")
      .tag("reason", reason)
      .register(meterRegistry)

  val oauth2RefreshGraceHitsCounter: Counter by lazy {
    Counter
      .builder("tolgee.oauth2.refresh.grace_hits")
      .description("Refresh tokens replayed within the grace window, where the grant was kept instead of revoked")
      .register(meterRegistry)
  }

  val oauth2CimdCapacityRefusalsCounter: Counter by lazy {
    Counter
      .builder("tolgee.oauth2.cimd.capacity_refusals")
      .description("CIMD resolutions refused for lack of capacity, so no metadata document was read")
      .register(meterRegistry)
  }

  // ==========================================================================
  // Batch Job Metrics
  // ==========================================================================

  val batchJobManagementItemAlreadyQueuedCounter: Counter by lazy {
    Counter
      .builder("tolgee.batch.job.execution.queue.already_queued")
      .description("Number of executions that were already queued, but retrieved again from db")
      .register(meterRegistry)
  }

  val batchJobManagementItemAlreadyLockedCounter: Counter by lazy {
    Counter
      .builder("tolgee.batch.job.execution.queue.already_locked")
      .description(
        "Number of executions that were already locked (by scheduled db retrieved or other pod) and are preprocessed redundantly",
      ).register(meterRegistry)
  }

  val batchJobManagementFailureWithRetryCounter: Counter by lazy {
    Counter
      .builder("tolgee.batch.job.execution.management.failure.retried")
      .description("Total number of failures when trying to store data about batch job execution (retried)")
      .register(meterRegistry)
  }

  val batchJobManagementTotalFailureFailedCounter: Counter by lazy {
    Counter
      .builder("tolgee.batch.job.execution.management.failure.failed")
      .description("Total number of failures when trying to store data about batch job execution (execution failed)")
      .register(meterRegistry)
  }

  val bigMetaStoringTimer: Timer by lazy {
    Timer
      .builder("tolgee.big_meta.storing.timer")
      .description("Time spent storing big meta data (sync)")
      .register(meterRegistry)
  }

  val bigMetaStoringAsyncTimer: Timer by lazy {
    Timer
      .builder("tolgee.big_meta.storing-async.timer")
      .description("Time spent storing big meta data (async)")
      .register(meterRegistry)
  }

  val bigMetaDeletingAsyncTimer: Timer by lazy {
    Timer
      .builder("tolgee.big_meta.deleting-async.timer")
      .description("Time spent deleting big meta data (async)")
      .register(meterRegistry)
  }

  val bigMetaNewDistancesComputeTimer: Timer by lazy {
    Timer
      .builder("tolgee.big_meta.new_distances.compute.timer")
      .description("Time spent computing new distances for big meta data")
      .register(meterRegistry)
  }

  // ==========================================================================
  // Batch Job Performance Metrics
  // ==========================================================================

  /**
   * Distribution of items processed per job.
   */
  val batchJobItemsProcessed: DistributionSummary by lazy {
    DistributionSummary
      .builder("tolgee.batch.job.items_processed")
      .description("Number of items processed per batch job")
      .publishPercentileHistogram()
      .register(meterRegistry)
  }

  fun recordJobCompleted(
    jobType: String,
    status: String,
    durationMs: Long,
  ) {
    Timer
      .builder("tolgee.batch.job.duration")
      .description("Total duration of batch jobs from creation to completion")
      .publishPercentileHistogram()
      .tag("job_type", jobType)
      .tag("status", status)
      .register(meterRegistry)
      .record(Duration.ofMillis(durationMs.coerceAtLeast(0)))

    Counter
      .builder("tolgee.batch.job.completed")
      .tag("job_type", jobType)
      .tag("status", status)
      .description("Total number of completed batch jobs")
      .register(meterRegistry)
      .increment()
  }

  fun recordJobStarted(
    jobType: String,
    jobCharacter: String,
  ) {
    Counter
      .builder("tolgee.batch.job.started")
      .tag("job_type", jobType)
      .tag("job_character", jobCharacter)
      .description("Total number of started batch jobs")
      .register(meterRegistry)
      .increment()
  }

  /**
   * Records queue wait time with tags.
   */
  fun recordQueueWaitTime(
    jobType: String,
    jobCharacter: String,
    waitTimeMs: Long,
  ) {
    Timer
      .builder("tolgee.batch.job.queue_wait")
      .description("Time jobs wait before first chunk executes")
      .publishPercentileHistogram()
      .tag("job_type", jobType)
      .tag("job_character", jobCharacter)
      .register(meterRegistry)
      .record(Duration.ofMillis(waitTimeMs.coerceAtLeast(0)))
  }

  /**
   * Records chunk execution time with tags.
   */
  fun recordChunkExecutionTime(
    jobType: String,
    status: String,
    executionTimeMs: Long,
  ) {
    Timer
      .builder("tolgee.batch.chunk.execution")
      .description("Time to execute a single batch job chunk")
      .publishPercentileHistogram()
      .tag("job_type", jobType)
      .tag("status", status)
      .register(meterRegistry)
      .record(Duration.ofMillis(executionTimeMs.coerceAtLeast(0)))
  }

  // ==========================================================================
  // Machine Translation Provider Metrics
  // ==========================================================================

  /**
   * Records the duration of a single call to a machine-translation provider
   * (one text/key). Tagged by service (GOOGLE, AWS, DEEPL, AZURE, BAIDU, PROMPT)
   * and outcome (success / error).
   */
  fun recordMtProviderCall(
    service: String,
    outcome: String,
    durationMs: Long,
  ) {
    Timer
      .builder("tolgee.mt.provider.call")
      .description("Time spent calling a machine-translation provider (per text/key)")
      .publishPercentileHistogram()
      .tag("service", service)
      .tag("outcome", outcome)
      .register(meterRegistry)
      .record(Duration.ofMillis(durationMs.coerceAtLeast(0)))
  }

  /**
   * Records the duration of a single translation-memory lookup
   * (TranslationMemoryService.getAutoTranslatedValue, the path hit by
   * AUTO_TRANSLATE / PRE_TRANSLATE_BT_TM chunks before the LLM call).
   * Tagged by outcome: hit (TM returned a value), miss (no match), error.
   */
  fun recordTranslationMemoryLookup(
    outcome: String,
    durationMs: Long,
  ) {
    Timer
      .builder("tolgee.translation.memory.lookup")
      .description("Time spent looking up a translation-memory match for a single (key, target-language) pair")
      .publishPercentileHistogram()
      .tag("outcome", outcome)
      .register(meterRegistry)
      .record(Duration.ofMillis(durationMs.coerceAtLeast(0)))
  }

  // Branch operations - Priority 1 (Must Have)
  val branchCreateTimer: Timer by lazy {
    Timer
      .builder("tolgee.branch.create.timer")
      .description("Time spent creating branches")
      .register(meterRegistry)
  }

  val branchDeleteTimer: Timer by lazy {
    Timer
      .builder("tolgee.branch.delete.timer")
      .description("Time spent deleting branches (includes cleanup)")
      .register(meterRegistry)
  }

  // Merge operations
  val branchMergePreviewTimer: Timer by lazy {
    Timer
      .builder("tolgee.branch.merge.preview.timer")
      .description("Time spent generating merge preview")
      .register(meterRegistry)
  }

  val branchMergeApplyTimer: Timer by lazy {
    Timer
      .builder("tolgee.branch.merge.apply.timer")
      .description("Time spent applying merge")
      .register(meterRegistry)
  }

  fun branchMergeConflictCounter(resolution: String): Counter =
    meterRegistry.counter("tolgee.branch.merge.conflicts.total", "resolution", resolution)

  // Branch operations - Priority 2 (Should Have)
  val branchCleanupBatchesCounter: Counter by lazy {
    Counter
      .builder("tolgee.branch.cleanup.batches.total")
      .description("Number of cleanup batches processed")
      .register(meterRegistry)
  }

  val languageStatsRefreshTimer: Timer by lazy {
    Timer
      .builder("tolgee.language_stats.refresh.timer")
      .description("Time spent refreshing language stats")
      .register(meterRegistry)
  }

  // ==========================================================================
  // Asynchronous Execution Metrics
  // ==========================================================================

  val streamingRejectedCounter: Counter by lazy {
    Counter
      .builder("tolgee.async.streaming.rejected")
      .description("Number of streaming requests rejected because the streaming pool and its queue were full")
      .register(meterRegistry)
  }

  val streamingQueueTimeoutCounter: Counter by lazy {
    Counter
      .builder("tolgee.async.streaming.queue_timeout")
      .description("Number of streaming requests that were queued and then aged out of the async timeout")
      .register(meterRegistry)
  }

  fun streamDurationTimer(streamType: StreamType): Timer =
    Timer
      .builder("tolgee.async.streaming.duration")
      .description("Time a streaming response occupies a streaming thread and a database connection")
      .tag("stream_type", streamType.tag)
      .publishPercentileHistogram()
      .register(meterRegistry)

  // ==========================================================================
  // Secrets Proxy Metrics
  // ==========================================================================

  fun secretsProxyAuthCheckCounter(result: String): Counter =
    Counter
      .builder("tolgee.secrets_proxy.auth_check")
      .description("Shadow checks of the secrets proxy auth-check endpoint, by outcome of the whole call")
      .tag("result", result)
      .register(meterRegistry)

  val secretsProxyKeyCheck: MultiGauge by lazy {
    MultiGauge
      .builder("tolgee.secrets_proxy.key_check")
      .description("1 when the last shadow check of the route, key name and model ended with this result")
      .register(meterRegistry)
  }
}

enum class EmailOutcome { SENT, SKIPPED, FAILED }

enum class WorkEndReason { CLICK, AWAY }

enum class DropStage { REVISION, CLASSIFY, COUNT }
