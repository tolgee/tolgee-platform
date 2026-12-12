package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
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
    val budget = NotificationWorkBudget(System.nanoTime(), budgetLimitMs())
    if (!expandPendingRevisionsWithinBudget(projectId, budget)) return
    val run = WorkRun(projectId, currentDateProvider.date)
    budget.startStage()
    dueItems.countDueItems(run, budget)
    workNotificationWriter.write(run)
  }

  private fun expandPendingRevisionsWithinBudget(
    projectId: Long,
    budget: NotificationWorkBudget,
  ): Boolean {
    while (true) {
      val page = notificationPendingRepository.findPendingRevisions(projectId, notificationsProperties.pageSize)
      if (page.isEmpty()) return true
      page.forEach { revision ->
        if (!budget.tryStartUnit()) return false
        if (!expandSafely(revision, budget)) return false
      }
    }
  }

  private fun expandSafely(
    revision: PendingRevision,
    budget: NotificationWorkBudget,
  ): Boolean {
    // A failed SQL statement aborts the Postgres transaction, so the run cannot go on after it.
    try {
      return expander.expandRevisionWithinBudget(revision, budget)
    } catch (e: DataAccessException) {
      throw e
    } catch (e: PersistenceException) {
      throw e
    } catch (e: Exception) {
      logger.error("Cannot process pending revision ${revision.revisionId}, dropping it", e)
      Sentry.captureException(e)
      notificationPendingRepository.deletePendingRevision(revision.revisionId)
      return true
    }
  }

  private fun budgetLimitMs(): Long {
    if (batchProperties.concurrency == 1) return notificationsProperties.runBudgetSingleSlotInMs
    return notificationsProperties.runBudgetInMs
  }

  private fun tryLockProject(projectId: Long): Boolean =
    entityManager
      .createNativeQuery("select pg_try_advisory_xact_lock(hashtextextended(:key, 0))")
      .setParameter("key", "notification-work-$projectId")
      .singleResult as Boolean
}
