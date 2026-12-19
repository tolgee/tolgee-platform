package io.tolgee.hateoas.notification

import io.tolgee.model.notifications.Notification
import io.tolgee.service.security.UserAccountService
import org.springframework.stereotype.Component

@Component
class OriginatingUserNotificationEnhancer(
  private val userAccountService: UserAccountService,
  private val notificationUserModelAssembler: NotificationUserModelAssembler,
) : NotificationEnhancer {
  override fun enhanceNotifications(notifications: Map<Notification, NotificationModel>) {
    val userIds = notifications.mapNotNull { (source, _) -> source.originatingUser?.id }.distinct()
    val users = userAccountService.findAll(userIds).associateBy { it.id }
    val seesMembers = mutableMapOf<Pair<Long?, Long>, Boolean>()

    notifications.forEach { (source, target) ->
      val user = source.originatingUser?.id?.let { users[it] } ?: return@forEach
      val recipientSeesMembers =
        seesMembers.getOrPut(source.project?.id to source.user.id) {
          notificationUserModelAssembler.recipientSeesMembers(source)
        }
      target.originatingUser = notificationUserModelAssembler.toModel(user, recipientSeesMembers)
    }
  }
}
