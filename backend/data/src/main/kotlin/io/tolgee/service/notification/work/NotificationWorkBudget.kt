package io.tolgee.service.notification.work

class NotificationWorkBudget(
  private val startNanos: Long,
  private val limitMs: Long,
) {
  private var stageStarted = false

  fun isUsedUp(): Boolean = System.nanoTime() - startNanos >= limitMs * 1_000_000

  fun startStage() {
    stageStarted = false
  }

  fun tryStartUnit(): Boolean {
    if (!stageStarted) {
      stageStarted = true
      return true
    }
    return !isUsedUp()
  }
}
