package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.notifications.NotificationType
import io.tolgee.service.notification.work.NotificationPendingRepository.DueItem
import io.tolgee.service.notification.work.NotificationPendingRepository.FlagWait
import io.tolgee.service.notification.work.NotificationPendingRepository.JobWait
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Date

@Component
class NotificationDueItems(
  private val tolgeeProperties: TolgeeProperties,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val notificationBusyTargets: NotificationBusyTargets,
  private val currentDateProvider: CurrentDateProvider,
  private val notificationProjectFlags: NotificationProjectFlags,
  private val workItemClassifier: WorkItemClassifier,
  private val workNotificationCounter: WorkNotificationCounter,
) {
  private val notificationsProperties get() = tolgeeProperties.notifications

  fun countDueItems(
    run: WorkRun,
    budget: NotificationWorkBudget,
  ) {
    val projectId = run.projectId
    val endedJobIds = notificationPendingRepository.findEndedWaitingJobIds(projectId)
    var context: RunContext? = null
    while (budget.tryStartUnit()) {
      val now = currentDateProvider.date
      val page =
        notificationPendingRepository.findDueItems(projectId, now, endedJobIds, notificationsProperties.pageSize)
      if (page.isEmpty()) return
      val runContext = context ?: loadContext(projectId).also { context = it }
      deferBlockedAndCountReady(page, runContext, run, now)
    }
  }

  private fun deferBlockedAndCountReady(
    page: List<DueItem>,
    context: RunContext,
    run: WorkRun,
    now: Date,
  ) {
    val jobWaits = mutableListOf<JobWait>()
    val flagWaits = mutableListOf<FlagWait>()
    val ready = mutableListOf<DueItem>()
    page.forEach { item ->
      if (item.type == NotificationType.COMMENT_ADDED.name) {
        ready.add(item)
        return@forEach
      }
      val jobWait = jobWait(item, context, now)
      if (jobWait != null) {
        jobWaits.add(jobWait)
        return@forEach
      }
      val flagWait = flagWait(item, context, now)
      if (flagWait != null) {
        flagWaits.add(flagWait)
        return@forEach
      }
      ready.add(item)
    }
    notificationPendingRepository.setJobWaits(jobWaits)
    notificationPendingRepository.setFlagWaits(flagWaits)
    countAndDeleteReadyItems(ready, context.flags, run)
  }

  private fun countAndDeleteReadyItems(
    items: List<DueItem>,
    flags: ProjectFlags,
    run: WorkRun,
  ) {
    workNotificationCounter.countPage(run, workItemClassifier.classify(items, flags))
    notificationPendingRepository.deleteItems(items.map { it.id })
  }

  /** A job holds the item until it ends, but at most the flag wait limit after the item was created. */
  private fun jobWait(
    item: DueItem,
    context: RunContext,
    now: Date,
  ): JobWait? {
    val limitAt = Date(item.createdAt.time + notificationsProperties.flagWaitLimitInMs)
    if (!now.before(limitAt)) return null
    val newKey = item.type == NotificationType.NEW_KEYS.name
    val jobId =
      context.busyTargets.blockingJobId(item.keyId, item.languageId, translationId(item), newKey) ?: return null
    return JobWait(item.id, jobId, limitAt)
  }

  private fun flagWait(
    item: DueItem,
    context: RunContext,
    now: Date,
  ): FlagWait? {
    if (!hasFlag(item, context)) return null
    val since = item.flagWaitSince ?: now
    val limitAt = since.time + notificationsProperties.flagWaitLimitInMs
    if (now.time >= limitAt) return null
    val backOff = ((now.time - item.createdAt.time) / 4).coerceIn(MIN_BACK_OFF_MS, MAX_BACK_OFF_MS)
    return FlagWait(item.id, since, Date(minOf(now.time + backOff, limitAt)))
  }

  private fun hasFlag(
    item: DueItem,
    context: RunContext,
  ): Boolean {
    if (item.aiReviewPending) return true
    return item.qaStale && context.flags.isQaOn(item.languageId)
  }

  private fun translationId(item: DueItem): Long? =
    item.itemId.takeIf {
      item.type ==
        NotificationType.TRANSLATIONS_TO_CHECK.name
    }

  private fun loadContext(projectId: Long): RunContext =
    RunContext(
      busyTargets = notificationBusyTargets.load(projectId),
      flags = notificationProjectFlags.load(projectId),
    )

  private class RunContext(
    val busyTargets: BusyTargets,
    val flags: ProjectFlags,
  )

  companion object {
    private val MIN_BACK_OFF_MS = Duration.ofMinutes(1).toMillis()
    private val MAX_BACK_OFF_MS = Duration.ofMinutes(10).toMillis()
  }
}
