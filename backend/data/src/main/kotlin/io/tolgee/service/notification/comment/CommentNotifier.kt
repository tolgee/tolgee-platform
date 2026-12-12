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
import io.tolgee.service.notification.SettingsSnapshot
import io.tolgee.service.notification.work.WorkRecipient
import io.tolgee.service.notification.work.WorkRecipients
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
  private val workRecipients: WorkRecipients,
) {
  fun notify(comment: TranslationComment) {
    val members = loadMembers(comment)
    val languageId = comment.translation.language.id
    val participants =
      translationCommentRepository.findAuthorsAndTexts(comment.translation.id, comment.id).flatMap { (authorId, text) ->
        CommentMentions.userIds(text as String) + authorId as Long
      }
    notifyRecipients(
      comment,
      members,
      mentioned = CommentMentions.userIds(comment.text),
      participants = participants.toSet(),
      readers =
        members.values
          .filter { languageId in it.notificationLanguageIds }
          .map { it.userId }
          .toSet(),
    )
  }

  fun notifyNewMentions(
    comment: TranslationComment,
    previousText: String,
  ) {
    val added = CommentMentions.userIds(comment.text) - CommentMentions.userIds(previousText)
    if (added.isEmpty()) return
    notifyRecipients(comment, loadMembers(comment), added, emptySet(), emptySet())
  }

  private fun loadMembers(comment: TranslationComment): Map<Long, WorkRecipient> =
    workRecipients.load(comment.translation.key.project.id).associateBy { it.userId }

  private fun notifyRecipients(
    comment: TranslationComment,
    members: Map<Long, WorkRecipient>,
    mentioned: Set<Long>,
    participants: Set<Long>,
    readers: Set<Long>,
  ) {
    val translation = comment.translation
    val project = translation.key.project
    val recipientIds = mentioned + participants + readers - comment.author.id
    if (recipientIds.isEmpty()) return

    val settings = notificationSettingsService.loadForRun(project.id, recipientIds)
    val notifications =
      userAccountService
        .getAllByIdsIncludingDeleted(recipientIds)
        .filter { it.deletedAt == null && it.disabledAt == null }
        .filter { canSee(project.id, it.id, translation.language.id, members) }
        .mapNotNull { recipient ->
          val type =
            notificationType(recipient.id, settings, mentioned, participants, readers) ?: return@mapNotNull null
          Notification().apply {
            user = recipient
            this.project = project
            this.type = type
            originatingUser = comment.author
            linkedComment = comment
          }
        }
    notificationService.notifyAboutComment(notifications, settings)
  }

  private fun notificationType(
    userId: Long,
    settings: SettingsSnapshot,
    mentioned: Set<Long>,
    participants: Set<Long>,
    readers: Set<Long>,
  ): NotificationType? {
    val inThread = userId in mentioned || userId in participants
    if (!inThread) return NotificationType.COMMENT_ADDED.takeIf { userId in readers }
    if (userId in readers && !mentionsOn(userId, settings)) return NotificationType.COMMENT_ADDED
    if (userId in mentioned) return NotificationType.COMMENT_MENTION
    return NotificationType.COMMENT_REPLY
  }

  private fun mentionsOn(
    userId: Long,
    settings: SettingsSnapshot,
  ) = NotificationChannel.entries.any { settings.isEnabled(userId, NotificationTypeGroup.MENTIONS, it) }

  /** Members are checked from the loaded permissions; anyone else (a public project's community) is loaded here. */
  private fun canSee(
    projectId: Long,
    userId: Long,
    languageId: Long,
    members: Map<Long, WorkRecipient>,
  ): Boolean {
    members[userId]?.let { return it.canView(languageId) }
    val permissions = permissionService.getProjectPermissionData(projectId, userId).computedPermissions
    if (Scope.TRANSLATIONS_VIEW !in permissions.expandedScopes) return false
    return runCatching { permissions.checkViewPermitted(languageId) }.isSuccess
  }
}
