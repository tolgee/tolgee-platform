package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.batch.BatchJobTargetProvider
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.data.BatchTranslationTargetItem
import io.tolgee.batch.data.TranslationTargetProduct
import io.tolgee.repository.notification.NotificationPendingRepository
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class NotificationBusyTargets(
  private val notificationPendingRepository: NotificationPendingRepository,
  private val batchJobTargetProvider: BatchJobTargetProvider,
  private val objectMapper: ObjectMapper,
) : Logging {
  fun load(projectId: Long): BusyTargets {
    val busy = BusyTargets()
    notificationPendingRepository
      .findUnfinishedJobs(projectId, WAIT_JOB_TYPES.map { it.name })
      .forEach { (jobId, type) -> addJobSafely(busy, jobId, BatchJobType.valueOf(type)) }
    return busy
  }

  private fun addJobSafely(
    busy: BusyTargets,
    jobId: Long,
    type: BatchJobType,
  ) {
    try {
      addJob(busy, jobId, type)
    } catch (e: Exception) {
      logger.error("Cannot read the target of batch job $jobId, its items don't wait for it", e)
      Sentry.captureException(e)
    }
  }

  private fun addJob(
    busy: BusyTargets,
    jobId: Long,
    type: BatchJobType,
  ) {
    val waitTarget = waitTargetOf(type) ?: return
    val target = batchJobTargetProvider.getTargetWithoutCaching(jobId)
    val job =
      when (waitTarget) {
        WaitTarget.KEY_LANGUAGES -> keyLanguageJob(jobId, target)
        WaitTarget.TRANSLATIONS -> BusyJob.Translations(jobId, toLongSet(target))
        WaitTarget.KEYS -> BusyJob.Keys(jobId, toLongSet(target))
      }
    busy.add(job, holdsNewKeys = type in KEY_EXISTENCE_JOB_TYPES)
  }

  /** A product target stays two id sets: a big job must not become one object per key and language. */
  private fun keyLanguageJob(
    jobId: Long,
    target: List<Any>,
  ): BusyJob {
    if (target is TranslationTargetProduct) {
      return BusyJob.KeyLanguageProduct(jobId, target.keyIds.toHashSet(), target.languageIds.toHashSet())
    }
    val type =
      objectMapper.typeFactory.constructCollectionType(List::class.java, BatchTranslationTargetItem::class.java)
    val items: List<BatchTranslationTargetItem> = objectMapper.convertValue(target, type)
    return BusyJob.KeyLanguagePairs(
      jobId,
      items.map { it.keyId }.toHashSet(),
      items.map { it.keyId to it.languageId }.toHashSet(),
    )
  }

  private fun toLongSet(target: List<Any>): Set<Long> = target.mapTo(HashSet()) { (it as Number).toLong() }

  private enum class WaitTarget {
    KEYS,
    KEY_LANGUAGES,
    TRANSLATIONS,
  }

  companion object {
    val WAIT_JOB_TYPES = BatchJobType.entries.filter { waitTargetOf(it) != null }.toSet()

    /** A new key is counted whatever happens to its translations; only these jobs decide if the key exists. */
    private val KEY_EXISTENCE_JOB_TYPES =
      setOf(BatchJobType.DELETE_KEYS, BatchJobType.HARD_DELETE_KEYS, BatchJobType.RESTORE_KEYS)

    /** No `else`: a new job type must say here if work items wait for it, and what its target holds. */
    private fun waitTargetOf(type: BatchJobType): WaitTarget? =
      when (type) {
        BatchJobType.AUTO_TRANSLATE,
        BatchJobType.MACHINE_TRANSLATE,
        BatchJobType.PRE_TRANSLATE_BT_TM,
        BatchJobType.QA_CHECK,
        -> WaitTarget.KEY_LANGUAGES

        BatchJobType.AI_REVIEW -> WaitTarget.TRANSLATIONS

        BatchJobType.COPY_TRANSLATIONS,
        BatchJobType.CLEAR_TRANSLATIONS,
        BatchJobType.SET_TRANSLATIONS_STATE,
        BatchJobType.DELETE_KEYS,
        BatchJobType.HARD_DELETE_KEYS,
        BatchJobType.RESTORE_KEYS,
        BatchJobType.AI_REVIEW_DEMOTION,
        -> WaitTarget.KEYS

        BatchJobType.AI_PLAYGROUND_TRANSLATE,
        BatchJobType.AI_PLAYGROUND_REVIEW,
        BatchJobType.TAG_KEYS,
        BatchJobType.UNTAG_KEYS,
        BatchJobType.SET_KEYS_NAMESPACE,
        BatchJobType.AUTOMATION,
        BatchJobType.BILLING_TRIAL_EXPIRATION_NOTICE,
        BatchJobType.BILLING_AUTO_UPGRADE_NOTICE,
        BatchJobType.BILLING_AUTO_UPGRADE_RENEWAL,
        BatchJobType.ASSIGN_TRANSLATION_LABEL,
        BatchJobType.UNASSIGN_TRANSLATION_LABEL,
        BatchJobType.NOTIFICATION_WORK,
        BatchJobType.NOTIFICATION_EMAIL,
        BatchJobType.NO_OP,
        -> null
      }
  }
}

class BusyTargets {
  private val jobs = mutableListOf<BusyJob>()
  private val newKeyJobIds = mutableSetOf<Long>()

  fun add(
    job: BusyJob,
    holdsNewKeys: Boolean,
  ) {
    jobs.add(job)
    if (holdsNewKeys) newKeyJobIds.add(job.jobId)
  }

  fun blockingJobId(
    keyId: Long,
    languageId: Long,
    translationId: Long?,
    newKey: Boolean = false,
  ): Long? =
    jobs
      .firstOrNull { (!newKey || it.jobId in newKeyJobIds) && it.blocks(keyId, languageId, translationId) }
      ?.jobId
}

sealed class BusyJob(
  val jobId: Long,
) {
  abstract fun blocks(
    keyId: Long,
    languageId: Long,
    translationId: Long?,
  ): Boolean

  class Keys(
    jobId: Long,
    private val keyIds: Set<Long>,
  ) : BusyJob(jobId) {
    override fun blocks(
      keyId: Long,
      languageId: Long,
      translationId: Long?,
    ) = keyId in keyIds
  }

  class KeyLanguageProduct(
    jobId: Long,
    private val keyIds: Set<Long>,
    private val languageIds: Set<Long>,
  ) : BusyJob(jobId) {
    override fun blocks(
      keyId: Long,
      languageId: Long,
      translationId: Long?,
    ) = keyId in keyIds && (languageId == KEY_LEVEL_LANGUAGE_ID || languageId in languageIds)
  }

  class KeyLanguagePairs(
    jobId: Long,
    private val keyIds: Set<Long>,
    private val keyLanguages: Set<Pair<Long, Long>>,
  ) : BusyJob(jobId) {
    override fun blocks(
      keyId: Long,
      languageId: Long,
      translationId: Long?,
    ): Boolean {
      if (languageId == KEY_LEVEL_LANGUAGE_ID) return keyId in keyIds
      return keyId to languageId in keyLanguages
    }
  }

  class Translations(
    jobId: Long,
    private val translationIds: Set<Long>,
  ) : BusyJob(jobId) {
    override fun blocks(
      keyId: Long,
      languageId: Long,
      translationId: Long?,
    ) = translationId != null && translationId in translationIds
  }
}
