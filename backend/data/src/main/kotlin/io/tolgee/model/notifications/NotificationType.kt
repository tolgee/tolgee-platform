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
  NEW_KEYS(NotificationTypeGroup.NEW_KEYS),
  TRANSLATIONS_TO_CHECK(NotificationTypeGroup.TRANSLATIONS_TO_CHECK),
  SUGGESTIONS(NotificationTypeGroup.SUGGESTIONS),
  COMMENT_MENTION(NotificationTypeGroup.MENTIONS),
  COMMENT_REPLY(NotificationTypeGroup.MENTIONS),
  COMMENT_ADDED(NotificationTypeGroup.COMMENTS),
  GIT_PUSH_FAILING(GIT_INTEGRATION),
  GIT_UPDATES_PAUSED(GIT_INTEGRATION),
  ;

  companion object {
    val WORK_TYPES = setOf(NEW_KEYS, TRANSLATIONS_TO_CHECK, SUGGESTIONS, COMMENT_ADDED)

    /** Must match the predicate of the `notification_open_work_uq` index, or `on conflict` finds no index. */
    val WORK_TYPES_SQL = WORK_TYPES.joinToString(", ", "(", ")") { "'${it.name}'" }
  }
}
