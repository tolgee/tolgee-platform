package io.tolgee.batch.request

data class NotificationEmailRequest(
  val targets: List<NotificationEmailTarget>,
)

/** One email: the summary of [userId], or a comment email when [commentNotificationId] is set. */
data class NotificationEmailTarget(
  val userId: Long = 0,
  val commentNotificationId: Long? = null,
)
