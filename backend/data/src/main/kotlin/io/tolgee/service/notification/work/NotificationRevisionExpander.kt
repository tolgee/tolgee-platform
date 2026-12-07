package io.tolgee.service.notification.work

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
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
    var current = revision
    while (true) {
      val pageSize = notificationsProperties.pageSize
      val page =
        notificationPendingRepository.expandRevisionPageAndCountReviews(
          current,
          pageSize,
          currentDateProvider.date,
        )
      if (page.rowCount < pageSize) {
        notificationPendingRepository.deletePendingRevision(revision.revisionId)
        return true
      }
      current = current.copy(cursorEntityClass = page.lastEntityClass, cursorEntityId = page.lastEntityId)
      notificationPendingRepository.updateCursor(revision.revisionId, page.lastEntityClass!!, page.lastEntityId!!)
      if (budget.isUsedUp()) return false
    }
  }
}
