package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.batch.BatchJobTargetProvider
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.data.BatchTranslationTargetItem
import io.tolgee.batch.data.TranslationTargetProduct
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
    val target = batchJobTargetProvider.getTargetWithoutCaching(jobId)
    val job =
      when (type) {
        in TRANSLATION_ITEM_TARGET_TYPES -> keyLanguageJob(jobId, target)
        BatchJobType.AI_REVIEW -> BusyJob.Translations(jobId, toLongSet(target))
        else -> BusyJob.Keys(jobId, toLongSet(target))
      }
    busy.add(job)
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

  companion object {
    val WAIT_JOB_TYPES =
      setOf(
        BatchJobType.AUTO_TRANSLATE,
        BatchJobType.MACHINE_TRANSLATE,
        BatchJobType.PRE_TRANSLATE_BT_TM,
        BatchJobType.COPY_TRANSLATIONS,
        BatchJobType.CLEAR_TRANSLATIONS,
        BatchJobType.SET_TRANSLATIONS_STATE,
        BatchJobType.DELETE_KEYS,
        BatchJobType.HARD_DELETE_KEYS,
        BatchJobType.RESTORE_KEYS,
        BatchJobType.AI_REVIEW_DEMOTION,
        BatchJobType.QA_CHECK,
        BatchJobType.AI_REVIEW,
      )

    private val TRANSLATION_ITEM_TARGET_TYPES =
      setOf(
        BatchJobType.AUTO_TRANSLATE,
        BatchJobType.MACHINE_TRANSLATE,
        BatchJobType.PRE_TRANSLATE_BT_TM,
        BatchJobType.QA_CHECK,
      )
  }
}

class BusyTargets {
  private val jobs = mutableListOf<BusyJob>()

  fun add(job: BusyJob) {
    jobs.add(job)
  }

  fun blockingJobId(
    keyId: Long,
    languageId: Long,
    translationId: Long?,
  ): Long? = jobs.firstOrNull { it.blocks(keyId, languageId, translationId) }?.jobId
}

/** A key-level item waits for any job with a target on its key, except AI review. */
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
