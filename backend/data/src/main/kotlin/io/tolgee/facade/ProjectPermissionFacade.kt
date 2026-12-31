package io.tolgee.facade

import io.tolgee.constants.Message
import io.tolgee.dtos.request.project.LanguagePermissions
import io.tolgee.dtos.request.project.RequestWithLanguagePermissions
import io.tolgee.exceptions.BadRequestException
import io.tolgee.model.Language
import io.tolgee.model.Permission
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.language.LanguageService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.SecurityService
import org.springframework.stereotype.Component

@Component
class ProjectPermissionFacade(
  private val authenticationFacade: AuthenticationFacade,
  private val languageService: LanguageService,
  private val permissionService: PermissionService,
  private val securityService: SecurityService,
) {
  fun checkNotCurrentUser(userId: Long) {
    if (userId == authenticationFacade.authenticatedUser.id) {
      throw BadRequestException(Message.CANNOT_SET_YOUR_OWN_PERMISSIONS)
    }
  }

  fun checkCanGrant(
    projectId: Long,
    type: ProjectPermissionType,
    languages: LanguagePermissions,
  ) = checkCanGrant(projectId, Permission(type = type), languages)

  fun checkCanGrant(
    projectId: Long,
    scopes: Set<Scope>,
    languages: LanguagePermissions,
  ) {
    Scope.assertProjectAssignable(scopes)
    checkCanGrant(projectId, Permission(type = null, scopes = scopes.toTypedArray()), languages)
  }

  private fun checkCanGrant(
    projectId: Long,
    granted: Permission,
    languages: LanguagePermissions,
  ) {
    permissionService.setPermissionLanguages(granted, languages, projectId)
    securityService.checkCanGrant(projectId, granted)
  }

  fun checkCanResetToOrganizationBase(
    projectId: Long,
    userId: Long,
  ) {
    val data = permissionService.getProjectPermissionData(projectId, userId)
    val resetChangesNothing =
      data.directPermissions == null || data.organizationRole == OrganizationRoleType.OWNER
    if (resetChangesNothing) return

    val grantedByReset =
      permissionService.computeProjectPermission(
        organizationRole = data.organizationRole,
        organizationBasePermission = data.organizationBasePermissions,
        directPermission = null,
        asScopedCredential = false,
        isGuest = false,
      )
    securityService.checkCanGrant(projectId, grantedByReset)
  }

  fun getLanguagesAndCheckFromProject(
    languages: Set<Long>?,
    projectId: Long,
  ): Set<Language> {
    languages?.let {
      val languageEntities = languageService.findByIdIn(languages)
      languageEntities.forEach {
        if (it.project.id != projectId || it.deletedAt != null) {
          throw BadRequestException(Message.LANGUAGE_NOT_FROM_PROJECT)
        }
      }
      return languageEntities.toSet()
    }
    return setOf()
  }

  fun getLanguages(
    params: RequestWithLanguagePermissions,
    projectId: Long,
  ): LanguagePermissions {
    return LanguagePermissions(
      view = this.getLanguagesAndCheckFromProject(params.viewLanguages, projectId),
      translate =
        this.getLanguagesAndCheckFromProject(
          params.translateLanguages ?: params.languages,
          projectId,
        ),
      stateChange =
        this.getLanguagesAndCheckFromProject(
          params.stateChangeLanguages,
          projectId,
        ),
      suggest =
        this.getLanguagesAndCheckFromProject(
          params.suggestLanguages,
          projectId,
        ),
      suggestManage =
        this.getLanguagesAndCheckFromProject(
          params.suggestManageLanguages,
          projectId,
        ),
    )
  }
}
