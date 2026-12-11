package io.tolgee.batch.request

import io.tolgee.model.notifications.NotificationType

data class NotificationEmailRequest(
  val targets: List<NotificationEmailTarget>,
)

/** One email: the summary of [userId], or the comment email of [type] when [commentId] is set. */
data class NotificationEmailTarget(
  val userId: Long = 0,
  val commentId: Long? = null,
  val type: NotificationType? = null,
)
