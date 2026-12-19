package io.tolgee.hateoas.notification

import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.hateoas.userAccount.SimpleUserAccountModel
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.Scope
import io.tolgee.model.notifications.Notification
import io.tolgee.service.security.PermissionService
import org.springframework.stereotype.Component

/**
 * [SimpleUserAccountModelAssembler] masks by the project and caller of the current request. A notification request
 * has no project and a websocket push runs outside the recipient's request, so the base result always shows the
 * username.
 */
@Component
class NotificationUserModelAssembler(
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val permissionService: PermissionService,
) {
  fun toModel(
    user: UserAccount,
    recipientSeesMembers: Boolean,
  ): SimpleUserAccountModel =
    simpleUserAccountModelAssembler.toModel(user).copy(username = visibleUsername(user.username, recipientSeesMembers))

  fun toModel(
    user: UserAccountDto,
    recipientSeesMembers: Boolean,
  ): SimpleUserAccountModel =
    simpleUserAccountModelAssembler.toModel(user).copy(username = visibleUsername(user.username, recipientSeesMembers))

  fun recipientSeesMembers(notification: Notification): Boolean {
    val projectId = notification.project?.id ?: return true
    val scopes = permissionService.getProjectPermissionData(projectId, notification.user.id).computedPermissions
    return Scope.MEMBERS_VIEW in scopes.expandedScopes
  }

  private fun visibleUsername(
    username: String,
    recipientSeesMembers: Boolean,
  ): String {
    if (recipientSeesMembers) return username
    return ""
  }
}
