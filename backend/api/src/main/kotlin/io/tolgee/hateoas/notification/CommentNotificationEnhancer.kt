package io.tolgee.hateoas.notification

import io.tolgee.dtos.ComputedPermissionDto
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.enums.Scope
import io.tolgee.model.notifications.Notification
import io.tolgee.model.translation.TranslationComment
import io.tolgee.service.notification.comment.CommentNotificationLink
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.translation.CommentMentions
import io.tolgee.service.translation.TranslationCommentService
import org.springframework.stereotype.Component

@Component
class CommentNotificationEnhancer(
  private val translationCommentService: TranslationCommentService,
  private val userAccountService: UserAccountService,
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val permissionService: PermissionService,
) : NotificationEnhancer {
  override fun enhanceNotifications(notifications: Map<Notification, NotificationModel>) {
    val commentIds = notifications.keys.mapNotNull { it.linkedComment?.id }.distinct()
    if (commentIds.isEmpty()) return
    val comments = translationCommentService.findAllForNotifications(commentIds).associateBy { it.id }
    val users = userAccountService.findMentionedUsers(comments.values.joinToString(" ") { it.text })
    val permissions = mutableMapOf<Pair<Long, Long>, ComputedPermissionDto>()

    notifications.forEach { (source, target) ->
      val comment = source.linkedComment?.id?.let { comments[it] } ?: return@forEach
      if (!canView(source.user.id, comment, permissions)) return@forEach
      val translation = comment.translation
      target.linkedComment =
        LinkedCommentModel(
          id = comment.id,
          text = comment.text,
          keyId = translation.key.id,
          keyName = translation.key.name,
          keyNamespace = translation.key.namespace?.name,
          languageTag = translation.language.tag,
          mentionedUsers =
            CommentMentions
              .userIds(comment.text)
              .mapNotNull { users[it] }
              .map { simpleUserAccountModelAssembler.toModel(it) },
        )
      target.link = CommentNotificationLink.of(comment)
    }
  }

  private fun canView(
    userId: Long,
    comment: TranslationComment,
    permissions: MutableMap<Pair<Long, Long>, ComputedPermissionDto>,
  ): Boolean {
    val projectId = comment.translation.key.project.id
    val computed =
      permissions.getOrPut(projectId to userId) {
        permissionService.getProjectPermissionData(projectId, userId).computedPermissions
      }
    if (Scope.TRANSLATIONS_VIEW !in computed.expandedScopes) return false
    return runCatching { computed.checkViewPermitted(comment.translation.language.id) }.isSuccess
  }
}
