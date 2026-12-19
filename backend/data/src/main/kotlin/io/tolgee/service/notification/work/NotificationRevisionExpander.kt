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
  ) {
    val after =
      ExpansionCursor(
        revision.revisionId,
        revision.cursorEntityClass ?: ExpansionCursor.START.entityClass,
        revision.cursorEntityId ?: ExpansionCursor.START.entityId,
      )
    expandWithinBudget(revision.projectId, listOf(revision.revisionId), after, budget)
  }

  fun expandFreshRevisionsWithinBudget(
    revisions: List<PendingRevision>,
    budget: NotificationWorkBudget,
  ) {
    if (revisions.isEmpty()) return
    require(revisions.all { it.cursorEntityClass == null }) { "A revision with a cursor must resume from it" }
    val revisionIds = revisions.map { it.revisionId }.sorted()
    expandWithinBudget(revisions.first().projectId, revisionIds, ExpansionCursor.START, budget)
  }

  private fun expandWithinBudget(
    projectId: Long,
    revisionIds: List<Long>,
    start: ExpansionCursor,
    budget: NotificationWorkBudget,
  ) {
    var after = start
    while (true) {
      val pageSize = notificationsProperties.pageSize
      val page =
        notificationPendingRepository.expandRevisionsPage(
          projectId,
          revisionIds.filter { it >= after.revisionId },
          after,
          pageSize,
          currentDateProvider.date,
        )
      if (page.rowCount < pageSize) {
        notificationPendingRepository.deletePendingRevisions(revisionIds.filter { it >= after.revisionId })
        return
      }
      val lastRevisionId = page.lastRevisionId!!
      notificationPendingRepository.deletePendingRevisions(
        revisionIds.filter { it in after.revisionId..<lastRevisionId },
      )
      after = ExpansionCursor(lastRevisionId, page.lastEntityClass!!, page.lastEntityId!!)
      notificationPendingRepository.updateCursor(lastRevisionId, after.entityClass, after.entityId)
      if (budget.isUsedUp()) return
    }
  }
}
