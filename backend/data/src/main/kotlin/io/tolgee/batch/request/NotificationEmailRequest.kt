package io.tolgee.batch.request

import com.fasterxml.jackson.annotation.JsonIgnore
import io.tolgee.model.notifications.NotificationType

data class NotificationEmailRequest(
  val targets: List<NotificationEmailTarget>,
)

/** Build it with [summary] or [comment]. */
data class NotificationEmailTarget(
  val userId: Long = 0,
  val commentId: Long? = null,
  val type: NotificationType? = null,
) {
  @get:JsonIgnore
  val isSummary get() = commentId == null

  companion object {
    fun summary(userId: Long) = NotificationEmailTarget(userId = userId)

    fun comment(
      userId: Long,
      commentId: Long,
      type: NotificationType,
    ) = NotificationEmailTarget(userId, commentId, type)
  }
}
