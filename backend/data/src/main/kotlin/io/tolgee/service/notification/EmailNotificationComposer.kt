package io.tolgee.service.notification

import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.util.I18n
import org.springframework.stereotype.Component

@Component
class EmailNotificationComposer(
  private val i18n: I18n,
  private val taskEmailComposer: TaskEmailComposer,
  private val mfaEmailComposer: MfaEmailComposer,
  private val passwordChangedEmailComposer: PasswordChangedEmailComposer,
  private val passkeyAddedEmailComposer: PasskeyAddedEmailComposer,
  private val gitAlertEmailComposer: GitAlertEmailComposer,
) {
  fun composeEmailSubject(notification: Notification) =
    i18n.translate("notifications.email.subject.${notification.type}")

  fun composeEmailText(notification: Notification) =
    when (notification.type) {
      NotificationType.TASK_ASSIGNED,
      NotificationType.TASK_FINISHED,
      NotificationType.TASK_CANCELED,
      -> taskEmailComposer

      NotificationType.MFA_ENABLED,
      NotificationType.MFA_DISABLED,
      -> mfaEmailComposer

      NotificationType.PASSKEY_ADDED,
      -> passkeyAddedEmailComposer

      NotificationType.PASSWORD_CHANGED,
      -> passwordChangedEmailComposer

      NotificationType.NEW_KEYS,
      NotificationType.TRANSLATIONS_TO_CHECK,
      NotificationType.SUGGESTIONS,
      -> throw IllegalStateException("Work notifications are emailed only in the summary")

      NotificationType.COMMENT_MENTION,
      NotificationType.COMMENT_REPLY,
      -> throw IllegalStateException("Comment emails use their own template, see CommentEmailSender")

      NotificationType.COMMENT_ADDED,
      -> throw IllegalStateException("Comments are emailed only in the summary")
      NotificationType.GIT_PUSH_FAILING,
      NotificationType.GIT_UPDATES_PAUSED,
      -> gitAlertEmailComposer
    }.composeEmail(notification)
}
