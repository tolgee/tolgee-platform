package io.tolgee.service.notification.comment

import io.tolgee.model.enums.Scope
import io.tolgee.model.notifications.Notification
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.model.translation.TranslationComment
import io.tolgee.repository.translation.TranslationCommentRepository
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.notification.NotificationSettingsService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.translation.CommentMentions
import org.springframework.stereotype.Component

@Component
class CommentNotifier(
  private val translationCommentRepository: TranslationCommentRepository,
  private val userAccountService: UserAccountService,
  private val permissionService: PermissionService,
  private val notificationService: NotificationService,
  private val notificationSettingsService: NotificationSettingsService,
) {
  fun notify(comment: TranslationComment) {
    val mentioned = CommentMentions.userIds(comment.text)
    val participants =
      translationCommentRepository.findAuthorsAndTexts(comment.translation.id, comment.id).flatMap { (authorId, text) ->
        CommentMentions.userIds(text as String) + authorId as Long
      }
    notifyRecipients(comment, mentioned, participants.toSet())
  }

  fun notifyNewMentions(
    comment: TranslationComment,
    previousText: String,
  ) {
    val added = CommentMentions.userIds(comment.text) - CommentMentions.userIds(previousText)
    notifyRecipients(comment, added, emptySet())
  }

  private fun notifyRecipients(
    comment: TranslationComment,
    mentioned: Set<Long>,
    participants: Set<Long>,
  ) {
    val translation = comment.translation
    val project = translation.key.project
    val recipientIds = mentioned + participants - comment.author.id
    if (recipientIds.isEmpty()) return

    val notifications =
      userAccountService
        .getAllByIdsIncludingDeleted(recipientIds)
        .filter { it.deletedAt == null && it.disabledAt == null }
        .filter { canSee(project.id, it.id, translation.language.id) }
        .map { recipient ->
          Notification().apply {
            user = recipient
            this.project = project
            type = notificationType(recipient.id, project.id, mentioned, participants)
            originatingUser = comment.author
            linkedComment = comment
          }
        }
    notificationService.notifyAboutComment(notifications)
  }

  private fun notificationType(
    userId: Long,
    projectId: Long,
    mentioned: Set<Long>,
    participants: Set<Long>,
  ): NotificationType {
    if (userId !in mentioned) return NotificationType.COMMENT_REPLY
    if (userId !in participants || mentionsOn(userId, projectId)) return NotificationType.COMMENT_MENTION
    return NotificationType.COMMENT_REPLY
  }

  private fun mentionsOn(
    userId: Long,
    projectId: Long,
  ) = NotificationChannel.entries.any {
    notificationSettingsService.isEnabled(userId, projectId, NotificationTypeGroup.MENTIONS, it, hasProjectEdit = false)
  }

  private fun canSee(
    projectId: Long,
    userId: Long,
    languageId: Long,
  ): Boolean {
    val permissions = permissionService.getProjectPermissionData(projectId, userId).computedPermissions
    if (Scope.TRANSLATIONS_VIEW !in permissions.expandedScopes) return false
    return runCatching { permissions.checkViewPermitted(languageId) }.isSuccess
  }
}
