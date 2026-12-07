package io.tolgee.service.notification.work

class NotificationWorkBudget(
  private val startNanos: Long,
  private val limitMs: Long,
) {
  fun isUsedUp(): Boolean = System.nanoTime() - startNanos >= limitMs * 1_000_000
}
