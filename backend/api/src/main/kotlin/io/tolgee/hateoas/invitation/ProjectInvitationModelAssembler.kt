package io.tolgee.hateoas.invitation

import io.tolgee.api.v2.controllers.V2InvitationController
import io.tolgee.hateoas.permission.PermissionWithAgencyModelAssembler
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.Invitation
import io.tolgee.model.Permission
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.security.SecurityService
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.hateoas.server.mvc.linkTo
import org.springframework.stereotype.Component

@Component
class ProjectInvitationModelAssembler(
  private val permissionWithAgencyModelAssembler: PermissionWithAgencyModelAssembler,
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val authenticationFacade: AuthenticationFacade,
  private val securityService: SecurityService,
) : RepresentationModelAssemblerSupport<Invitation, ProjectInvitationModel>(
    V2InvitationController::class.java,
    ProjectInvitationModel::class.java,
  ) {
  override fun toModel(entity: Invitation): ProjectInvitationModel {
    val permission = entity.permission!!
    val code = entity.code.takeIf { permission.agency == null && canInviteWith(permission) }
    val model =
      ProjectInvitationModel(
        id = entity.id!!,
        code = code,
        type = permission.type,
        permittedLanguageIds = permission.translateLanguages.map { it.id },
        createdAt = entity.createdAt!!,
        invitedUserName = entity.name,
        invitedUserEmail = entity.email,
        permission = permissionWithAgencyModelAssembler.toModel(permission),
        createdBy = entity.createdBy?.let { simpleUserAccountModelAssembler.toModel(it) },
      ).add(linkTo<V2InvitationController> { deleteInvitation(entity.id!!) }.withRel("delete"))
    code?.let { model.add(linkTo<V2InvitationController> { acceptInvitation(it) }.withRel("accept")) }
    return model
  }

  private fun canInviteWith(permission: Permission): Boolean {
    val projectId = permission.project!!.id
    if (authenticationFacade.isReadOnly) return false
    return securityService.getCurrentPermittedScopes(projectId).contains(Scope.MEMBERS_EDIT) &&
      securityService.canGrant(projectId, permission)
  }
}
