package io.tolgee.service.notification.comment

import io.tolgee.Metrics
import io.tolgee.batch.request.NotificationEmailTarget
import io.tolgee.component.FrontendUrlProvider
import io.tolgee.component.reporting.BusinessEventPublisher
import io.tolgee.component.reporting.OnBusinessEventToCaptureEvent
import io.tolgee.email.EmailService
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.translation.TranslationComment
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.translation.CommentMentions
import io.tolgee.service.translation.TranslationCommentService
import io.tolgee.util.Logging
import io.tolgee.util.logger
import org.hibernate.validator.internal.constraintvalidators.bv.EmailValidator
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.Locale

@Component
class CommentEmailSender(
  private val translationCommentService: TranslationCommentService,
  private val userAccountService: UserAccountService,
  private val emailService: EmailService,
  private val frontendUrlProvider: FrontendUrlProvider,
  private val metrics: Metrics,
  private val businessEventPublisher: BusinessEventPublisher,
) : Logging {
  @Transactional
  fun send(target: NotificationEmailTarget) {
    val comment = target.commentId?.let { translationCommentService.find(it) } ?: return
    val type = target.type ?: return
    val recipient = userAccountService.findActive(target.userId) ?: return
    if (!hasEmailAddress(recipient.username)) return count(type, "skipped")
    val translation = comment.translation
    val frontendUrl =
      frontendUrlProvider.stableUrl ?: return count(type, "skipped").also { logger.warn(MISSING_FRONTEND_URL) }
    try {
      sendEmail(recipient.username, type, comment, frontendUrl)
    } catch (e: Exception) {
      count(type, "failed")
      throw e
    }
    count(type, "sent")
    businessEventPublisher.publish(
      OnBusinessEventToCaptureEvent(
        eventName = "NOTIFICATION_EMAIL_SENT",
        userAccountId = recipient.id,
        projectId = translation.key.project.id,
        data = mapOf("emailKind" to type.name, "notificationTypes" to listOf(type.name)),
      ),
    )
  }

  private fun count(
    type: NotificationType,
    outcome: String,
  ) = metrics.notificationEmailCounter(type.name, outcome).increment()

  private fun sendEmail(
    recipient: String,
    type: NotificationType,
    comment: TranslationComment,
    frontendUrl: String,
  ) {
    val translation = comment.translation
    emailService.sendEmailTemplate(
      recipient = recipient,
      template = "comment-notification",
      locale = Locale.ENGLISH,
      properties =
        mapOf(
          "type" to type.name,
          "authorName" to comment.author.name,
          "keyName" to translation.key.name,
          "languageName" to translation.language.name,
          "commentText" to textWithNames(comment.text),
          "link" to frontendUrl + CommentNotificationLink.of(comment) + "&" + emailSourceParams(type),
          "settingsLink" to frontendUrlProvider.getNotificationSettingsUrl(),
        ),
    )
  }

  private fun textWithNames(text: String): String {
    val users = userAccountService.findMentionedUsers(text)
    return CommentMentions.replace(text) { id -> users[id]?.let { "@${it.name}" }.orEmpty() }
  }

  companion object {
    private val EMAIL_VALIDATOR = EmailValidator()

    /** Self-hosted instances start with a user named "admin": mail to it fails and is retried. */
    fun hasEmailAddress(username: String) = EMAIL_VALIDATOR.isValid(username, null)

    /** The webapp reports a page opened from an email by these parameters. */
    fun emailSourceParams(type: NotificationType) = "notificationSource=email&notificationType=${type.name}"

    const val MISSING_FRONTEND_URL = "tolgee.front-end-url is not set, so notification emails cannot link to Tolgee"
  }
}
