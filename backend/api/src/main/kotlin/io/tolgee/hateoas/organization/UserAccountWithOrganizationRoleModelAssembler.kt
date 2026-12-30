package io.tolgee.hateoas.organization

import io.tolgee.api.isMfaEnabled
import io.tolgee.api.v2.controllers.V2UserController
import io.tolgee.hateoas.project.SimpleProjectModelAssembler
import io.tolgee.model.Project
import io.tolgee.model.views.UserAccountWithOrganizationRoleView
import io.tolgee.service.AvatarService
import org.springframework.hateoas.server.mvc.RepresentationModelAssemblerSupport
import org.springframework.stereotype.Component

data class OrganizationMemberData(
  val user: UserAccountWithOrganizationRoleView,
  val projectsWithDirectPermission: List<Project>,
  val exposeDetails: Boolean,
)

@Component
class UserAccountWithOrganizationRoleModelAssembler(
  private val simpleProjectModelAssembler: SimpleProjectModelAssembler,
  private val avatarService: AvatarService,
) : RepresentationModelAssemblerSupport<OrganizationMemberData, UserAccountWithOrganizationRoleModel>(
    V2UserController::class.java,
    UserAccountWithOrganizationRoleModel::class.java,
  ) {
  override fun toModel(data: OrganizationMemberData): UserAccountWithOrganizationRoleModel {
    val user = data.user
    return UserAccountWithOrganizationRoleModel(
      id = user.id,
      name = user.name,
      username = user.username,
      organizationRole = user.organizationRole,
      projectsWithDirectPermission =
        data.projectsWithDirectPermission
          .takeIf { data.exposeDetails }
          ?.map { simpleProjectModelAssembler.toModel(it) },
      mfaEnabled = user.isMfaEnabled.takeIf { data.exposeDetails },
      avatar = avatarService.getAvatarLinks(user.avatarHash),
      managed = user.managed == true,
      disabled = user.disabledAt != null,
    )
  }
}
