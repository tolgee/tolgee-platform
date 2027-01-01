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
      mentionedEarlier = earlier.flatMap { (_, text) -> CommentMentions.userIds(text) }.toSet(),
      earlierAuthors = earlier.mapNotNull { (authorId, _) -> authorId }.toSet(),
    )
  }

  fun notifyNewMentions(
    comment: TranslationComment,
    previousText: String,
  ) {
    val added = CommentMentions.userIds(comment.text) - CommentMentions.userIds(previousText)
    if (added.isEmpty()) return
    notifyRecipients(comment, mentioned = added, mentionedEarlier = emptySet(), earlierAuthors = emptySet())
  }

  private fun notifyRecipients(
    comment: TranslationComment,
    mentioned: Set<Long>,
    mentionedEarlier: Set<Long>,
    earlierAuthors: Set<Long>,
  ) {
    val translation = comment.translation
    val project = translation.key.project
    val mentionable = userAccountService.findMentionableIds(project.id, project.public, mentioned + mentionedEarlier)
    val recipientIds = mentionable + earlierAuthors - comment.author.id
    if (recipientIds.isEmpty()) return

    val settings = notificationSettingsService.loadSnapshot(project.id, recipientIds)
    val notifications =
      userAccountService
        .getAllByIdsIncludingDeleted(recipientIds)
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
