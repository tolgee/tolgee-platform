package io.tolgee.service.notification.work

import io.tolgee.model.notifications.NotificationType
import java.util.Date

class WorkRun(
  val projectId: Long,
  val startedAt: Date,
) {
  var recipients: Map<Long, WorkRecipient>? = null
  var openStartedAt: MutableMap<Pair<Long, NotificationType>, Date>? = null
  val deltas = mutableMapOf<Pair<Long, NotificationType>, Delta>()

  val isLoaded get() = ::recipients.isInitialized

  fun bellStartedAt(
    userId: Long,
    type: NotificationType,
  ): Date = bellStartedAt.getOrPut(userId to type) { startedAt }

  fun add(
    userId: Long,
    type: NotificationType,
    reason: String?,
  ) {
    val delta = deltas.getOrPut(userId to type) { Delta() }
    delta.number++
    reason?.let { delta.reasons.merge(it, 1, Int::plus) }
  }

  class Delta {
    var number = 0
    val reasons = mutableMapOf<String, Int>()
  }
}
