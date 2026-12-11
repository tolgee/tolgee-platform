package io.tolgee.service.notification.work

import io.tolgee.model.notifications.NotificationType
import java.util.Date

class WorkRun(
  val projectId: Long,
  val startedAt: Date,
) {
  lateinit var recipients: Map<Long, WorkRecipient>
  lateinit var bellStartedAt: MutableMap<Pair<Long, NotificationType>, Date>
  lateinit var summarySince: MutableMap<Pair<Long, NotificationType>, Date>
  val bellDeltas = mutableMapOf<Pair<Long, NotificationType>, Delta>()
  val summaryDeltas = mutableMapOf<Pair<Long, NotificationType>, Delta>()

  val isLoaded get() = ::recipients.isInitialized

  fun bellStartedAt(
    userId: Long,
    type: NotificationType,
  ): Date = bellStartedAt.getOrPut(userId to type) { startedAt }

  fun summarySince(
    userId: Long,
    type: NotificationType,
  ): Date = summarySince.getOrPut(userId to type) { startedAt }

  fun addBell(
    userId: Long,
    type: NotificationType,
    reason: String?,
  ) = bellDeltas.add(userId, type, reason)

  fun addSummary(
    userId: Long,
    type: NotificationType,
    reason: String?,
  ) = summaryDeltas.add(userId, type, reason)

  private fun MutableMap<Pair<Long, NotificationType>, Delta>.add(
    userId: Long,
    type: NotificationType,
    reason: String?,
  ) {
    val delta = getOrPut(userId to type) { Delta() }
    delta.number++
    reason?.let { delta.reasons.merge(it, 1, Int::plus) }
  }

  class Delta {
    var number = 0
    val reasons = mutableMapOf<String, Int>()
  }
}
