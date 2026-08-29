package io.tolgee.security

import io.tolgee.activity.ActivityHolder
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.cacheable.isAdmin
import io.tolgee.dtos.cacheable.isSupporterOrAdmin
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.exceptions.ProjectNotFoundException
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.SecurityService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class ProjectContextService(
  private val authenticationFacade: AuthenticationFacade,
  private val projectService: ProjectService,
  private val organizationService: OrganizationService,
  private val securityService: SecurityService,
  private val projectHolder: ProjectHolder,
  private val organizationHolder: OrganizationHolder,
  private val activityHolder: ActivityHolder,
  private val appProjectContextBinder: AppProjectContextBinder,
) {
  private val logger = LoggerFactory.getLogger(this::class.java)

  fun setup(
    projectId: Long,
    requiredScopes: Array<Scope>?,
    useDefaultPermissions: Boolean,
    isWriteOperation: Boolean,
  ) {
    val project =
      projectService.findDto(projectId)
        ?: throw missingProjectException()

    setup(project, requiredScopes, useDefaultPermissions, isWriteOperation)
  }

  private fun missingProjectException(): RuntimeException {
    // An app token must not tell a missing project apart from one it simply can't reach — otherwise it
    // could enumerate project ids. AppProjectContextBinder already returns APP_ACCESS_FORBIDDEN for an
    // existing project the app isn't bound to; a missing one has to answer the same way.
    if (authenticationFacade.isAppAuth) return PermissionException(Message.APP_ACCESS_FORBIDDEN)
    return NotFoundException(Message.PROJECT_NOT_FOUND)
  }

  /**
   * Sets up project context with admin bypass support.
   *
   * When a permission check fails, admins and supporters (for read-only operations)
   * can bypass the check. If the user has zero access and can't even bypass for
   * read-only, a [ProjectNotFoundException] is thrown to hide project existence.
   */
  fun setup(
    project: ProjectDto,
    requiredScopes: Array<Scope>?,
    useDefaultPermissions: Boolean,
    isWriteOperation: Boolean,
  ) {
    appProjectContextBinder.bind(project)

    val userId = authenticationFacade.authenticatedUserOrGuest.id
    var bypassed = false

    // Before the scope gate: a credential pointed at a project it does not cover is told so, rather than being told
    // the project does not exist because its permitted-scope set came back empty.
    validateScopedCredential(project, userId)

    if (useDefaultPermissions || requiredScopes != null) {
      val scopes = securityService.getCurrentPermittedScopes(project.id)

      if (scopes.isEmpty()) {
        if (!canBypass(isWriteOperation)) {
          logger.debug(
            "Rejecting access to proj#{} for user#{} - No view permissions",
            project.id,
            userId,
          )

          if (authenticationFacade.isAppAuth) {
            throwAppScopePermissionDenied(requiredScopes)
          }

          if (!canBypassForReadOnly()) {
            // Security consideration: if the user cannot see the project, pretend it does not exist.
            denyOrAskGuestToSignIn(ProjectNotFoundException(project.id))
          }

          // Admin access for read-only operations is allowed, but it's not enough for the current operation.
          denyOrAskGuestToSignIn(PermissionException())
        }

        bypassed = true
      }

      if (requiredScopes != null) {
        val missing = requiredScopes.toSet() - scopes
        if (missing.isNotEmpty()) {
          if (!canBypass(isWriteOperation)) {
            logger.debug(
              "Rejecting access to proj#{} for user#{} - Insufficient permissions",
              project.id,
              userId,
            )

            denyOrAskGuestToSignIn(
              PermissionException(
                Message.OPERATION_NOT_PERMITTED,
                missing.map { it.value },
              ),
            )
          }

          bypassed = true
        }
      }
    }

    if (bypassed) {
      logger.info(
        "Use of admin privileges: user#{} failed local security checks for proj#{}",
        userId,
        project.id,
      )
    }

    populateHolders(project)
  }

  private fun throwAppScopePermissionDenied(requiredScopes: Array<Scope>?): Nothing {
    throw PermissionException(
      Message.OPERATION_NOT_PERMITTED,
      requiredScopes?.map { it.value } ?: emptyList(),
    )
  }

  private fun populateHolders(project: ProjectDto) {
    projectHolder.project = project
    activityHolder.activityRevision.projectId = project.id
    organizationHolder.organization =
      organizationService.findDto(project.organizationOwnerId)
        ?: throw NotFoundException(Message.ORGANIZATION_NOT_FOUND)
  }

  private fun validateScopedCredential(
    project: ProjectDto,
    userId: Long,
  ) {
    val credential = authenticationFacade.scopedCredential ?: return
    if (credential.coversProject(project.id)) return

    // The user's own access answers first: telling a credential "wrong project" for a project its user cannot see
    // would turn any scoped credential into an instance-wide project-existence oracle.
    if (securityService.getProjectPermissionScopesNoApiKey(project.id, userId).isNullOrEmpty()) {
      throw ProjectNotFoundException(project.id)
    }
    throw PermissionException(credential.projectMismatchMessage)
  }

  private val canUseAdminPermissions
    get() =
      !authenticationFacade.isGuest &&
        !authenticationFacade.isScopedCredential &&
        !authenticationFacade.isAppAuth

  private fun canBypass(isWriteOperation: Boolean): Boolean {
    if (!canUseAdminPermissions) return false
    if (authenticationFacade.authenticatedUser.isAdmin()) return true
    return !isWriteOperation && canBypassForReadOnly()
  }

  private fun canBypassForReadOnly(): Boolean {
    return canUseAdminPermissions && authenticationFacade.authenticatedUser.isSupporterOrAdmin()
  }

  private fun denyOrAskGuestToSignIn(exception: Exception): Nothing {
    authenticationFacade.requireNotGuest()
    throw exception
  }
}
