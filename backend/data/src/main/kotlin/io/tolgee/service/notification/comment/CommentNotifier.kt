package io.tolgee.service.notification.comment

import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.translation.TranslationComment
import io.tolgee.repository.translation.TranslationCommentRepository
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.translation.CommentMentions
import org.springframework.stereotype.Component

/** Mentions and replies, at once. Plain comments are counted by the work run, see `WorkItemClassifier`. */
@Component
class CommentNotifier(
  private val translationCommentRepository: TranslationCommentRepository,
  private val userAccountService: UserAccountService,
  private val permissionService: PermissionService,
  private val notificationService: NotificationService,
  private val notificationSettingsService: NotificationSettingsService,
) {
  fun notify(comment: TranslationComment) {
    val earlier =
      translationCommentRepository
        .findEarlierAuthorsAndTexts(comment.translation.id, comment.id)
        .map { (authorId, text) -> authorId as Long? to text as String }
    notifyRecipients(
      comment,
      mentioned = CommentMentions.userIds(comment.text),
      recipientIds = CommentMentions.threadUserIds(comment.text, earlier) { mentionable(comment, it) },
    )
  }

  fun notifyNewMentions(
    comment: TranslationComment,
    previousText: String,
  ) {
    val added = CommentMentions.userIds(comment.text) - CommentMentions.userIds(previousText)
    if (added.isEmpty()) return
    notifyRecipients(comment, mentioned = added, recipientIds = mentionable(comment, added))
  }

  private fun notifyRecipients(
    comment: TranslationComment,
    mentioned: Set<Long>,
    recipientIds: Set<Long>,
  ) {
    val translation = comment.translation
    val project = translation.key.project
    val otherRecipientIds = recipientIds - comment.author.id
    if (otherRecipientIds.isEmpty()) return

    val settings = notificationSettingsService.loadSnapshot(project.id, otherRecipientIds)
    val notifications =
      userAccountService
        .getAllByIdsIncludingDeleted(otherRecipientIds)
        .filter { it.deletedAt == null && it.disabledAt == null }
        .filter { settings.mentionsOn(it.id) && canSee(project.id, it.id, translation.language.id) }
        .map { recipient ->
          Notification().apply {
            user = recipient
            this.project = project
            type = typeFor(recipient.id, mentioned)
            originatingUser = comment.author
            linkedComment = comment
          }
        }
    notificationService.notifyAboutComment(notifications, settings)
  }

  private fun mentionable(
    comment: TranslationComment,
    userIds: Set<Long>,
  ) = userAccountService.findMentionableIds(comment.translation.key.project.id, userIds)

  private fun typeFor(
    recipientId: Long,
    mentioned: Set<Long>,
  ): NotificationType {
    if (recipientId in mentioned) return NotificationType.COMMENT_MENTION
    return NotificationType.COMMENT_REPLY
  }

  private fun canSee(
    projectId: Long,
    userId: Long,
    languageId: Long,
  ) = permissionService.getProjectPermissionData(projectId, userId).computedPermissions.canViewTranslations(languageId)
}
