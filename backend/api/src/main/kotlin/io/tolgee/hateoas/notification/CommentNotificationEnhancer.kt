package io.tolgee.hateoas.notification

import io.tolgee.dtos.ComputedPermissionDto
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
  private val notificationUserModelAssembler: NotificationUserModelAssembler,
  private val permissionService: PermissionService,
) : NotificationEnhancer {
  override fun enhanceNotifications(notifications: Map<Notification, NotificationModel>) {
    val commentIds = notifications.keys.mapNotNull { it.linkedComment?.id }.distinct()
    if (commentIds.isEmpty()) return
    val comments = translationCommentService.findAllForNotifications(commentIds).associateBy { it.id }
    val users =
      comments.values
        .groupBy { it.translation.key.project }
        .flatMap { (project, projectComments) ->
          val mentioned =
            userAccountService.findMentionedUsers(
              project.id,
              project.public,
              projectComments.joinToString(" ") { it.text },
            )
          projectComments.map { it.id to mentioned }
        }.toMap()
    val permissions = mutableMapOf<Pair<Long, Long>, ComputedPermissionDto>()

    notifications.forEach { (source, target) ->
      val comment = source.linkedComment?.id?.let { comments[it] } ?: return@forEach
      val computed = permissionsOf(source.user.id, comment, permissions)
      val translation = comment.translation
      if (!computed.canViewTranslations(translation.language.id)) return@forEach
      val seesMembers = Scope.MEMBERS_VIEW in computed.expandedScopes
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
              .mapNotNull { users[comment.id]?.get(it) }
              .map { notificationUserModelAssembler.toModel(it, seesMembers) },
        )
      target.link = CommentNotificationLink.of(comment)
    }
  }

  private fun permissionsOf(
    userId: Long,
    comment: TranslationComment,
    permissions: MutableMap<Pair<Long, Long>, ComputedPermissionDto>,
  ): ComputedPermissionDto {
    val projectId = comment.translation.key.project.id
    return permissions.getOrPut(projectId to userId) {
      permissionService.getProjectPermissionData(projectId, userId).computedPermissions
    }
  }
}
