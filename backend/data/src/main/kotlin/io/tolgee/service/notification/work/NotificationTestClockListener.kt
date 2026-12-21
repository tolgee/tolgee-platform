package io.tolgee.service.notification.work

import io.tolgee.development.OnDateForced
import io.tolgee.repository.notification.NotificationPendingRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.util.Date

@Component
class NotificationTestClockListener(
  private val notificationPendingRepository: NotificationPendingRepository,
) {
  @EventListener
  fun onDateForced(event: OnDateForced) {
    notificationPendingRepository.moveTimesBackTo(event.value ?: Date())
  }
}
