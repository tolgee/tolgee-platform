package io.tolgee.hateoas.invitation

import io.tolgee.api.v2.controllers.V2InvitationController
import io.tolgee.hateoas.userAccount.SimpleUserAccountModelAssembler
import io.tolgee.model.Invitation
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.organization.OrganizationRoleService
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.hateoas.server.mvc.linkTo
import org.springframework.stereotype.Component

@Component
class OrganizationInvitationModelAssembler(
  private val simpleUserAccountModelAssembler: SimpleUserAccountModelAssembler,
  private val authenticationFacade: AuthenticationFacade,
  private val organizationRoleService: OrganizationRoleService,
) : RepresentationModelAssemblerSupport<Invitation, OrganizationInvitationModel>(
    V2InvitationController::class.java,
    OrganizationInvitationModel::class.java,
  ) {
  override fun toModel(entity: Invitation): OrganizationInvitationModel {
    val organizationRole = entity.organizationRole!!
    val code = entity.code.takeIf { canManageMembers(organizationRole.organization!!.id) }
    val model =
      OrganizationInvitationModel(
        entity.id!!,
        code,
        organizationRole.type,
        entity.createdAt!!,
        invitedUserName = entity.name,
        invitedUserEmail = entity.email,
        createdBy = entity.createdBy?.let { simpleUserAccountModelAssembler.toModel(it) },
      ).add(linkTo<V2InvitationController> { deleteInvitation(entity.id!!) }.withRel("delete"))
    code?.let { model.add(linkTo<V2InvitationController> { acceptInvitation(it) }.withRel("accept")) }
    return model
  }

  private fun canManageMembers(organizationId: Long): Boolean {
    if (authenticationFacade.isReadOnly) return false
    return organizationRoleService.currentUserHoldsScopesOrIsAdmin(
      organizationId,
      listOf(Scope.ORGANIZATION_MEMBERS_MANAGE),
    )
  }
}
