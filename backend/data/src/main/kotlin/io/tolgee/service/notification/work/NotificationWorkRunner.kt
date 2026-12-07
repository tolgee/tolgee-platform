package io.tolgee.service.notification.work

import io.sentry.Sentry
import io.tolgee.configuration.tolgee.BatchProperties
import io.tolgee.configuration.tolgee.NotificationsProperties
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
  private val notificationsProperties: NotificationsProperties,
  private val batchProperties: BatchProperties,
) : Logging {
  private val notificationsProperties get() = tolgeeProperties.notifications
  private val batchProperties get() = tolgeeProperties.batch

  @Transactional
  fun run(projectId: Long) {
    if (!tryLockProject(projectId)) return
    val budget = NotificationWorkBudget(System.nanoTime(), budgetLimitMs())
    var started = false
    while (true) {
      val page = notificationPendingRepository.findPendingRevisions(projectId, notificationsProperties.pageSize)
      if (page.isEmpty()) return
      page.forEach { revision ->
        if (started && budget.isUsedUp()) return
        started = true
        if (!expandSafely(revision, budget)) return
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
