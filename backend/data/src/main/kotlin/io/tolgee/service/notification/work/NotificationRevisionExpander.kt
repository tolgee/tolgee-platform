package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.repository.notification.ExpansionCursor
import io.tolgee.repository.notification.NotificationPendingRepository
import io.tolgee.repository.notification.PendingRevision
import org.springframework.stereotype.Component

@Component
class NotificationRevisionExpander(
  private val tolgeeProperties: TolgeeProperties,
  private val notificationPendingRepository: NotificationPendingRepository,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val notificationsProperties get() = tolgeeProperties.notifications

  fun expandRevisionWithinBudget(
    revision: PendingRevision,
    budget: NotificationWorkBudget,
  ): Boolean {
    val after =
      ExpansionCursor(
        revision.revisionId,
        revision.cursorEntityClass ?: ExpansionCursor.START.entityClass,
        revision.cursorEntityId ?: ExpansionCursor.START.entityId,
      )
    return expandWithinBudget(revision.projectId, listOf(revision.revisionId), after, budget)
  }

  /** Revisions without a cursor, expanded together: one query per page instead of one per revision. */
  fun expandRevisionsWithinBudget(
    revisions: List<PendingRevision>,
    budget: NotificationWorkBudget,
  ): Boolean {
    if (revisions.isEmpty()) return true
    val revisionIds = revisions.map { it.revisionId }.sorted()
    return expandWithinBudget(revisions.first().projectId, revisionIds, ExpansionCursor.START, budget)
  }

  private fun expandWithinBudget(
    projectId: Long,
    revisionIds: List<Long>,
    start: ExpansionCursor,
    budget: NotificationWorkBudget,
  ): Boolean {
    var after = start
    while (true) {
      val pageSize = notificationsProperties.pageSize
      val page =
        notificationPendingRepository.expandRevisionsPage(
          projectId,
          revisionIds,
          after,
          pageSize,
          currentDateProvider.date,
        )
      if (page.rowCount < pageSize) {
        notificationPendingRepository.deletePendingRevisions(revisionIds.filter { it >= after.revisionId })
        return true
      }
      val lastRevisionId = page.lastRevisionId!!
      notificationPendingRepository.deletePendingRevisions(
        revisionIds.filter { it in after.revisionId..<lastRevisionId },
      )
      after = ExpansionCursor(lastRevisionId, page.lastEntityClass!!, page.lastEntityId!!)
      notificationPendingRepository.updateCursor(lastRevisionId, after.entityClass, after.entityId)
      if (budget.isUsedUp()) return false
    }
  }
}
