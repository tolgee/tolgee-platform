package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.DropStage
import io.tolgee.Metrics
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.repository.notification.NotificationPendingRepository
import io.tolgee.repository.notification.PendingRevision
import io.tolgee.service.project.ProjectService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceException
import org.springframework.dao.DataAccessException
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class NotificationWorkRunner(
  private val tolgeeProperties: TolgeeProperties,
  private val entityManager: EntityManager,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val expander: NotificationRevisionExpander,
  private val dueItems: NotificationDueItems,
  private val currentDateProvider: CurrentDateProvider,
  private val workNotificationWriter: WorkNotificationWriter,
  private val projectService: ProjectService,
  private val metrics: Metrics,
) : Logging {
  private val notificationsProperties get() = tolgeeProperties.notifications
  private val batchProperties get() = tolgeeProperties.batch

  @Transactional
  fun run(projectId: Long) {
    if (!tryLockProject(projectId)) return
    if (projectService.findDto(projectId) == null) {
      notificationPendingRepository.deleteAllByProjectId(projectId)
      return
    }
    val startNanos = System.nanoTime()
    val limitMs = budgetLimitMs()
    expandPendingRevisionsWithinBudget(
      projectId,
      NotificationWorkBudget(
        startNanos,
        limitMs * EXPANSION_SHARE_PERCENT / 100,
      ),
    )
    val run = WorkRun(projectId, currentDateProvider.date)
    dueItems.countDueItems(run, NotificationWorkBudget(startNanos, limitMs))
    workNotificationWriter.write(run)
  }

  private fun expandPendingRevisionsWithinBudget(
    projectId: Long,
    budget: NotificationWorkBudget,
  ) {
    while (true) {
      val page = notificationPendingRepository.findPendingRevisions(projectId, notificationsProperties.pageSize)
      if (page.isEmpty()) return
      val (started, fresh) = page.partition { it.cursorEntityClass != null }
      started.forEach { revision ->
        if (!budget.tryStartUnit()) return
        expandOrDrop(revision, budget)
      }
      if (fresh.isEmpty()) continue
      if (!budget.tryStartUnit()) return
      expandTogetherOrOneByOne(fresh, budget)
    }
  }

  private fun expandTogetherOrOneByOne(
    revisions: List<PendingRevision>,
    budget: NotificationWorkBudget,
  ) {
    try {
      expander.expandFreshRevisionsWithinBudget(revisions, budget)
    } catch (e: Exception) {
      if (isDatabaseError(e)) throw e
      logger.warn("Cannot expand ${revisions.size} pending revisions together, expanding them one by one", e)
      currentState(revisions).forEach {
        expandOrDrop(it, budget)
        if (budget.isUsedUp()) return
      }
    }
  }

  /** Pages written before the error stay, so a revision resumes from its saved cursor or is already gone. */
  private fun currentState(revisions: List<PendingRevision>): List<PendingRevision> {
    val ids = revisions.map { it.revisionId }.toSet()
    return notificationPendingRepository
      .findPendingRevisions(revisions.first().projectId, notificationsProperties.pageSize)
      .filter { it.revisionId in ids }
  }

  private fun expandOrDrop(
    revision: PendingRevision,
    budget: NotificationWorkBudget,
  ) {
    try {
      expander.expandRevisionWithinBudget(revision, budget)
    } catch (e: Exception) {
      if (isDatabaseError(e)) throw e
      logger.error("Cannot process pending revision ${revision.revisionId}, dropping it", e)
      Sentry.captureException(e)
      metrics.workNotificationDroppedCounter(DropStage.REVISION).increment()
      notificationPendingRepository.deletePendingRevision(revision.revisionId)
    }
  }

  /** A failed SQL statement aborts the Postgres transaction, so the run cannot go on after it. */
  private fun isDatabaseError(e: Exception) = e is DataAccessException || e is PersistenceException

  private fun budgetLimitMs(): Long {
    if (batchProperties.concurrency == 1) return notificationsProperties.runBudgetSingleSlotInMs
    return notificationsProperties.runBudgetInMs
  }

  private fun tryLockProject(projectId: Long): Boolean =
    entityManager
      .createNativeQuery("select pg_try_advisory_xact_lock(hashtextextended(:key, 0))")
      .setParameter("key", "$PROJECT_LOCK_PREFIX$projectId")
      .singleResult as Boolean

  companion object {
    const val PROJECT_LOCK_PREFIX = "notification-work-"

    /** The rest of the run counts what is expanded, so steady changes cannot use up every run on expansion. */
    private const val EXPANSION_SHARE_PERCENT = 60
  }
}
