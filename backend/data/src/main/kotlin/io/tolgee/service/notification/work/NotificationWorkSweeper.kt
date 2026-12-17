package io.tolgee.service.notification.work

import io.tolgee.Metrics
import io.tolgee.batch.BatchJobService
import io.tolgee.batch.data.BatchJobType
import io.tolgee.batch.request.NotificationWorkRequest
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.Project
import io.tolgee.repository.notification.NotificationPendingRepository
import io.tolgee.repository.notification.ProjectPendingTimes
import io.tolgee.util.Logging
import io.tolgee.util.executeInNewTransaction
import io.tolgee.util.logger
import io.tolgee.util.runSentryCatching
import jakarta.annotation.PostConstruct
import jakarta.persistence.EntityManager
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.PlatformTransactionManager
import java.time.Duration
import java.util.Date

@Component
class NotificationWorkSweeper(
  private val tolgeeProperties: TolgeeProperties,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val batchJobService: BatchJobService,
  private val currentDateProvider: CurrentDateProvider,
  private val lockingProvider: LockingProvider,
  private val schedulingManager: SchedulingManager,
  private val transactionManager: PlatformTransactionManager,
  private val entityManager: EntityManager,
  private val metrics: Metrics,
) : Logging {
  private val notificationsProperties get() = tolgeeProperties.notifications

  @Volatile
  var oldestPendingRevisionAt: Date? = null

  @Volatile
  var mostOverdueRecheckAt: Date? = null

  @Volatile
  var pendingRevisionCount: Long = 0

  @PostConstruct
  fun registerMetrics() {
    metrics.registerNotificationBacklog(
      { ageSeconds(oldestPendingRevisionAt) },
      { ageSeconds(mostOverdueRecheckAt) },
      { pendingRevisionCount.toDouble() },
    )
  }

  @EventListener(ApplicationReadyEvent::class)
  fun scheduleSweep() {
    if (!notificationsProperties.sweeperEnabled) return
    schedulingManager.scheduleWithFixedDelay(::sweep, Duration.ofMillis(notificationsProperties.sweeperIntervalInMs))
  }

  fun sweep() {
    lockingProvider.withLockingIfFree(LOCK_NAME, Duration.ofMillis(notificationsProperties.sweeperIntervalInMs)) {
      runSentryCatching {
        executeInNewTransaction(transactionManager) { startDueWork() }
      }
    }
  }

  private fun startDueWork() {
    val now = currentDateProvider.date
    val projectIds = notificationPendingRepository.findProjectIdsWithPendingRevisions()
    val times = notificationPendingRepository.findPendingTimes(projectIds)
    oldestPendingRevisionAt = times.minOfOrNull { it.oldest }
    pendingRevisionCount = times.sumOf { it.revisions }
    warnWhenBacklogIsOld(times, now)

    val rechecks = notificationPendingRepository.findEarliestRechecks()
    val overdue = rechecks.filter { !it.earliest.after(now) }
    mostOverdueRecheckAt = overdue.minOfOrNull { it.earliest }

    val dueProjectIds =
      times.filter { isDue(it, now) }.map { it.projectId }.toSet() +
        overdue.map { it.projectId } +
        notificationPendingRepository.findProjectIdsWithEndedJobWaits()
    val blocked = notificationPendingRepository.findBlockedProjectIds(dueProjectIds.toList(), failedAfter(now))
    (dueProjectIds - blocked).forEach { startJob(it) }
  }

  private fun isDue(
    times: ProjectPendingTimes,
    now: Date,
  ): Boolean {
    val quietSince = now.time - notificationsProperties.quietTimeInMs
    val waitedSince = now.time - notificationsProperties.maxWaitInMs
    return times.newest.time <= quietSince || times.oldest.time <= waitedSince
  }

  private fun startJob(projectId: Long) {
    batchJobService.startJob(
      request = NotificationWorkRequest(projectId),
      project = entityManager.getReference(Project::class.java, projectId),
      author = null,
      type = BatchJobType.NOTIFICATION_WORK,
      isHidden = true,
    )
  }

  private fun warnWhenBacklogIsOld(
    times: List<ProjectPendingTimes>,
    now: Date,
  ) {
    val oldest = times.minByOrNull { it.oldest } ?: return
    if (now.time - oldest.oldest.time < BACKLOG_WARNING_AGE.toMillis()) return
    logger.warn(
      "Work notifications are behind: project ${oldest.projectId} has changes older than ${BACKLOG_WARNING_AGE.toMinutes()} minutes",
    )
  }

  private fun failedAfter(now: Date) = Date(now.time - notificationsProperties.failureBackoffInMs)

  private fun ageSeconds(since: Date?): Double {
    if (since == null) return 0.0
    return (currentDateProvider.date.time - since.time) / 1000.0
  }

  companion object {
    private const val LOCK_NAME = "notification_work_sweeper_lock"
    private val BACKLOG_WARNING_AGE = Duration.ofMinutes(15)
  }
}
