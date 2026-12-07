package io.tolgee.service.notification.work

import org.springframework.stereotype.Component

@Component
class NotificationRevisionExpander(
  private val tolgeeProperties: TolgeeProperties,
  private val notificationPendingRepository: NotificationPendingRepository,
) {
  private val notificationsProperties get() = tolgeeProperties.notifications

  fun expandRevisionWithinBudget(
    revision: PendingRevision,
    budget: NotificationWorkBudget,
  ): Boolean {
    notificationPendingRepository.deletePendingRevision(revision.revisionId)
    return true
  }
}
