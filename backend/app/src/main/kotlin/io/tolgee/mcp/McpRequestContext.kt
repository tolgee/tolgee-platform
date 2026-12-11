package io.tolgee.mcp

import io.tolgee.activity.ActivityHandlerInterceptor
import io.tolgee.activity.ActivityHolder
import io.tolgee.constants.Message
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.PermissionException
import io.tolgee.security.OrganizationHolder
import io.tolgee.security.ProjectContextService
import io.tolgee.security.ProjectNotSelectedException
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.AuthenticationInterceptor
import io.tolgee.security.authentication.EmailValidationInterceptor
import io.tolgee.security.authentication.ReadOnlyModeInterceptor
import io.tolgee.security.authentication.SsoAuthenticationInterceptor
import io.tolgee.security.authorization.FeatureAuthorizationInterceptor
import io.tolgee.security.authorization.OrganizationAuthorizationInterceptor
import io.tolgee.security.authorization.OrganizationFeatureGuard
import io.tolgee.security.ratelimit.RateLimitInterceptor
import io.tolgee.security.ratelimit.RateLimitService
import io.tolgee.service.organization.OrganizationRoleService
import org.springframework.stereotype.Component
import java.time.Duration

@Component
class McpRequestContext(
  private val authenticationFacade: AuthenticationFacade,
  private val organizationRoleService: OrganizationRoleService,
  private val organizationHolder: OrganizationHolder,
  private val activityHolder: ActivityHolder,
  private val organizationFeatureGuard: OrganizationFeatureGuard,
  private val rateLimitService: RateLimitService,
  private val projectContextService: ProjectContextService,
  private val emailValidationInterceptor: EmailValidationInterceptor,
  private val ssoAuthenticationInterceptor: SsoAuthenticationInterceptor,
) {
  fun <T> executeAs(
    spec: ToolEndpointSpec,
    projectId: Long? = null,
    block: () -> T,
  ): T {
    // The /mcp/** path is not authenticated at the security filter chain (see WebSecurityConfig), so that list of tools is publicly available and can be health-checked by tools like glama.ai
    // so unauthenticated tool calls reach this point and must be rejected here.
    requireAuthenticated()
    // Order mirrors the HTTP interceptor chain:
    // 0. EmailValidationInterceptor + SsoAuthenticationInterceptor (HIGHEST_PRECEDENCE)
    checkEmailVerified()
    checkForcedSso()
    // 0. AppAccessInterceptor — MCP has no app-specific route, so app tokens are denied outright.
    denyAppTokens()
    // 1. RateLimitInterceptor
    applyRateLimit(spec)
    // 2. AuthenticationInterceptor (token type check)
    checkTokenType(spec)
    // 3–4. Reuses [ProjectContextService.setup], mirrors [ProjectAuthorizationInterceptor.preHandleInternal]
    if (!spec.isGlobalRoute) {
      val resolvedProjectId = projectId ?: resolveImplicitProjectId()
      projectContextService.setup(
        resolvedProjectId,
        spec.requiredScopes,
        spec.useDefaultPermissions,
        spec.isWriteOperation,
      )
    }
    checkOrgRole(spec)
    // 5. ReadOnlyModeInterceptor
    checkReadOnlyMode(spec)
    // 6. FeatureAuthorizationInterceptor
    checkFeatures(spec)
    // 7. ActivityHandlerInterceptor (sets activity type + business event metadata)
    setupActivity(spec)
    emitPostHogEvent(spec)
    return block()
  }

  private fun checkEmailVerified() {
    emailValidationInterceptor.checkEmailVerificationOrThrow(authenticationFacade.authenticatedUser)
  }

  private fun checkForcedSso() {
    ssoAuthenticationInterceptor.checkNonSsoAccessAllowed(authenticationFacade.authenticatedUser)
  }

  private fun requireAuthenticated() {
    if (authenticationFacade.authenticatedUserOrNull == null) {
      throw AuthenticationException(Message.UNAUTHENTICATED)
    }
  }

  /** Mirrors [io.tolgee.security.authentication.AppAccessInterceptor], which does not run off the MVC chain. */
  private fun denyAppTokens() {
    if (authenticationFacade.isAppAuth) {
      throw PermissionException(Message.APP_ACCESS_FORBIDDEN)
    }
  }

  /**
   * The MCP endpoint is a RouterFunction, so [AuthenticationInterceptor] never runs for it and its path-keyed OAuth
   * rule cannot apply — this check is what stands in for it.
   */
  private fun checkTokenType(spec: ToolEndpointSpec) {
    if (!authenticationFacade.isApiAuthentication) return

    if (authenticationFacade.isOAuthTokenAuth && !spec.allowsOAuthToken) {
      throw PermissionException(Message.OAUTH_ACCESS_NOT_ALLOWED)
    }

    when (spec.allowedTokenType) {
      AuthTokenType.ONLY_PAT -> {
        if (authenticationFacade.isProjectApiKeyAuth) {
          throw PermissionException(Message.PAK_ACCESS_NOT_ALLOWED)
        }
      }
      AuthTokenType.ONLY_PAK -> {
        if (authenticationFacade.isPersonalAccessTokenAuth) {
          throw PermissionException(Message.PAT_ACCESS_NOT_ALLOWED)
        }
      }
      AuthTokenType.ANY -> {}
    }
  }

  /** Mirrors [RateLimitInterceptor.preHandle] */
  private fun applyRateLimit(spec: ToolEndpointSpec) {
    val policy = spec.rateLimitPolicy ?: return
    rateLimitService.checkPerUserRateLimit(
      "mcp.${spec.mcpOperation}",
      policy.limit,
      Duration.ofMillis(policy.refillDurationInMs),
    )
  }

  /** Mirrors [ReadOnlyModeInterceptor.preHandleInternal] */
  private fun checkReadOnlyMode(spec: ToolEndpointSpec) {
    if (!spec.isWriteOperation) return
    if (authenticationFacade.isReadOnly) {
      throw PermissionException(Message.OPERATION_NOT_PERMITTED_IN_READ_ONLY_MODE)
    }
  }

  /** Mirrors [OrganizationAuthorizationInterceptor.preHandleInternal], reuses [OrganizationRoleService.getOrganizationScopes] */
  private fun checkOrgRole(spec: ToolEndpointSpec) {
    val requiredScopes = spec.requiredOrgScopes?.toSet() ?: return
    if (authenticationFacade.isOAuthTokenAuth) {
      throw PermissionException(Message.OAUTH_ACCESS_NOT_ALLOWED)
    }
    val orgId = organizationHolder.organizationOrNull?.id ?: return
    val userId = authenticationFacade.authenticatedUser.id

    if (!organizationRoleService.getOrganizationScopes(userId, orgId).containsAll(requiredScopes)) {
      throw PermissionException()
    }
  }

  /** Mirrors [FeatureAuthorizationInterceptor.preHandleInternal], reuses [OrganizationFeatureGuard] */
  private fun checkFeatures(spec: ToolEndpointSpec) {
    val orgId = organizationHolder.organizationOrNull?.id ?: return

    if (spec.requiredFeatures != null) {
      organizationFeatureGuard.checkFeaturesEnabled(orgId, spec.requiredFeatures)
    }

    if (spec.requiredOneOfFeatures != null) {
      organizationFeatureGuard.checkOneOfFeaturesEnabled(orgId, spec.requiredOneOfFeatures)
    }
  }

  /** Mirrors [ActivityHandlerInterceptor.preHandle] */
  private fun setupActivity(spec: ToolEndpointSpec) {
    val activityType = spec.activityType ?: return
    activityHolder.activity = activityType
  }

  private fun resolveImplicitProjectId(): Long =
    authenticationFacade.implicitProjectId ?: throw ProjectNotSelectedException()

  private fun emitPostHogEvent(spec: ToolEndpointSpec) {
    activityHolder.businessEventData["mcp"] = "true"
    activityHolder.businessEventData["mcp_operation"] = spec.mcpOperation
  }
}
