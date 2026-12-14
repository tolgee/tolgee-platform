package io.tolgee.model.notifications

import io.tolgee.model.notifications.NotificationTypeGroup.ACCOUNT_SECURITY
import io.tolgee.model.notifications.NotificationTypeGroup.GIT_INTEGRATION
import io.tolgee.model.notifications.NotificationTypeGroup.TASKS

enum class NotificationType(
  val group: NotificationTypeGroup,
) {
  TASK_ASSIGNED(TASKS),
  TASK_FINISHED(TASKS),
  TASK_CANCELED(TASKS),
  MFA_ENABLED(ACCOUNT_SECURITY),
  MFA_DISABLED(ACCOUNT_SECURITY),
  PASSKEY_ADDED(ACCOUNT_SECURITY),
  PASSWORD_CHANGED(ACCOUNT_SECURITY),
  GIT_PUSH_FAILING(GIT_INTEGRATION),
  GIT_UPDATES_PAUSED(GIT_INTEGRATION),
}
