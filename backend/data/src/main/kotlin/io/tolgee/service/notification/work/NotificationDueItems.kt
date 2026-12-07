package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.NotificationsProperties
import io.tolgee.constants.Feature
import io.tolgee.repository.qa.LanguageQaConfigRepository
import io.tolgee.service.notification.work.NotificationPendingRepository.DueItem
import io.tolgee.service.notification.work.NotificationPendingRepository.FlagWait
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Date

@Component
class NotificationDueItems(
  private val tolgeeProperties: TolgeeProperties,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val notificationBusyTargets: NotificationBusyTargets,
  private val currentDateProvider: CurrentDateProvider,
  private val projectService: ProjectService,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val languageQaConfigRepository: LanguageQaConfigRepository,
) {
  fun process(
    projectId: Long,
    budget: NotificationWorkBudget,
  ) {
    val endedJobIds = notificationPendingRepository.findEndedWaitingJobIds(projectId)
    var context: RunContext? = null
    while (budget.tryStartUnit()) {
      val now = currentDateProvider.date
      val page =
        notificationPendingRepository.findDueItems(projectId, now, endedJobIds, notificationsProperties.pageSize)
      if (page.isEmpty()) return
      val runContext = context ?: loadContext(projectId).also { context = it }
      deferBlockedAndCountReady(page, runContext, now)
    }
  }

  private fun deferBlockedAndCountReady(
    page: List<DueItem>,
    context: RunContext,
    now: Date,
  ) {
    val jobWaits = mutableMapOf<Long, Long>()
    val flagWaits = mutableListOf<FlagWait>()
    val ready = mutableListOf<Long>()
    page.forEach { item ->
      val jobId = context.busyTargets.blockingJobId(item.keyId, item.languageId, translationId(item))
      if (jobId != null) {
        jobWaits[item.id] = jobId
        return@forEach
      }
      val flagWait = flagWait(item, context, now)
      if (flagWait != null) {
        flagWaits.add(flagWait)
        return@forEach
      }
      ready.add(item.id)
    }
    notificationPendingRepository.setJobWaits(jobWaits)
    notificationPendingRepository.setFlagWaits(flagWaits)
    onReady(ready)
  }

  private fun onReady(itemIds: List<Long>) {
    notificationPendingRepository.deleteItems(itemIds)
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
    return item.qaStale && context.qaOn && item.languageId !in context.qaDisabledLanguageIds
  }

  private fun translationId(item: DueItem): Long? =
    item.itemId.takeIf { item.type == "TRANSLATIONS_TO_CHECK" }

  private fun loadContext(projectId: Long): RunContext {
    val project = projectService.getDto(projectId)
    val qaOn = project.useQaChecks && projectFeatureGuard.isFeatureEnabled(Feature.QA_CHECKS, project)
    return RunContext(
      busyTargets = notificationBusyTargets.load(projectId),
      qaOn = qaOn,
      qaDisabledLanguageIds = qaDisabledLanguageIds(projectId, qaOn),
    )
  }

  private fun qaDisabledLanguageIds(
    projectId: Long,
    qaOn: Boolean,
  ): Set<Long> {
    if (!qaOn) return emptySet()
    return languageQaConfigRepository.findDisabledLanguageIds(projectId)
  }

  private class RunContext(
    val busyTargets: BusyTargets,
    val qaOn: Boolean,
    val qaDisabledLanguageIds: Set<Long>,
  )

  companion object {
    private val MIN_BACK_OFF_MS = Duration.ofMinutes(1).toMillis()
    private val MAX_BACK_OFF_MS = Duration.ofMinutes(10).toMillis()
  }
}
