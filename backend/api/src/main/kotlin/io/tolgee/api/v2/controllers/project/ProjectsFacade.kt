package io.tolgee.api.v2.controllers.project

import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.component.enabledFeaturesProvider.EnabledFeaturesProvider
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.request.project.CreateProjectRequest
import io.tolgee.dtos.request.project.ProjectFilters
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.Scope
import io.tolgee.model.views.ProjectWithLanguagesView
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.language.LanguageService
import io.tolgee.service.organization.OrganizationRoleService
import io.tolgee.service.project.ProjectCreationService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.SecurityService
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service

@Service
class ProjectsFacade(
  private val projectService: ProjectService,
  private val projectCreationService: ProjectCreationService,
  private val organizationRoleService: OrganizationRoleService,
  private val permissionService: PermissionService,
  private val authenticationFacade: AuthenticationFacade,
  private val validator: Validator,
  private val projectHolder: ProjectHolder,
  private val languageService: LanguageService,
  private val enabledFeaturesProvider: EnabledFeaturesProvider,
  private val securityService: SecurityService,
) : McpFacade {
  class ProjectDetail(
    val project: ProjectDto,
    val languages: List<LanguageDto>,
    val enabledFeatures: List<Feature>,
    val scopes: Set<Scope>,
  )

  fun getDetail(): ProjectDetail {
    val project = projectHolder.project
    return ProjectDetail(
      project = project,
      languages = languageService.findAll(project.id).sortedBy { it.tag },
      enabledFeatures = enabledFeaturesProvider.get(project.organizationOwnerId).filterNot { it.hidden },
      scopes = securityService.getCurrentPermittedScopes(project.id),
    )
  }

  fun findPermitted(
    pageable: Pageable,
    search: String?,
    filters: ProjectFilters? = null,
    literalSearch: Boolean = false,
  ): Page<ProjectWithLanguagesView> =
    projectService.findPermittedInOrganizationPaged(
      pageable,
      search,
      filters = filters,
      literalSearch = literalSearch,
    )

  fun createProject(dto: CreateProjectRequest): ProjectWithLanguagesView {
    validator.checkValid(dto)
    checkOAuthTokenMayCreateProjects(dto.organizationId)
    organizationRoleService.checkOrganizationScopes(
      dto.organizationId,
      listOf(Scope.ORGANIZATION_PROJECTS_CREATE),
      Message.USER_IS_NOT_OWNER_OR_MAINTAINER_OF_ORGANIZATION,
    )
    val project = projectCreationService.createProject(dto)
    if (organizationRoleService.findType(dto.organizationId) == OrganizationRoleType.MAINTAINER) {
      permissionService.grantFullAccessToProject(authenticationFacade.authenticatedUserEntity, project)
    }
    return projectService.getView(project.id)
  }

  /**
   * A token bound to selected projects or to another organization is refused: the new project would be outside what
   * its user consented to.
   * The user's own role must hold the scope: a token gets no server admin bypass.
   */
  private fun checkOAuthTokenMayCreateProjects(organizationId: Long) {
    if (!authenticationFacade.isOAuthTokenAuth) return
    val credential = authenticationFacade.scopedCredential
    val allowed =
      credential != null &&
        credential.projectIds == null &&
        Scope.ORGANIZATION_PROJECTS_CREATE in credential.scopes &&
        (credential.organizationId == null || credential.organizationId == organizationId)
    if (!allowed) throw PermissionException(Message.OAUTH_ACCESS_NOT_ALLOWED)
    val userScopes =
      organizationRoleService.getOrganizationScopes(
        authenticationFacade.authenticatedUser.id,
        organizationId,
      )
    if (Scope.ORGANIZATION_PROJECTS_CREATE !in userScopes) {
      throw PermissionException(Message.USER_IS_NOT_OWNER_OR_MAINTAINER_OF_ORGANIZATION)
    }
  }
}
