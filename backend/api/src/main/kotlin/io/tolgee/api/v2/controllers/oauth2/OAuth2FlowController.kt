package io.tolgee.api.v2.controllers.oauth2

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.api.v2.controllers.IController
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.ProjectDto
import io.tolgee.dtos.request.oauth2.OAuth2AuthorizeRequest
import io.tolgee.dtos.request.oauth2.OAuth2ConsentRequest
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.hateoas.oauth2.ConsentInfoModel
import io.tolgee.hateoas.oauth2.OAuth2AuthorizeResultModel
import io.tolgee.hateoas.oauth2.OAuth2ProjectModel
import io.tolgee.hateoas.oauth2.OAuth2RedirectModel
import io.tolgee.model.enums.OrganizationRoleType
import io.tolgee.openApiDocs.OpenApiHideFromPublicDocs
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.RequiresSuperAuthentication
import io.tolgee.security.oauth2.OAuth2AuthorizationService
import io.tolgee.security.oauth2.OAuth2Client
import io.tolgee.security.oauth2.OAuth2ClientRegistry
import io.tolgee.security.oauth2.OAuth2Error
import io.tolgee.security.oauth2.OAuth2IssuerResolver
import io.tolgee.security.oauth2.OAuth2Redirects
import io.tolgee.security.oauth2.OAuth2Scopes
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.organization.OrganizationRoleService
import io.tolgee.service.organization.OrganizationService
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.SecurityService
import io.tolgee.util.nullIfBlank
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The consent screen's own API. `/oauth2/authorize` is a bare redirect into the SPA, so everything that needs to know
 * *who* is authorizing happens here instead, on the webapp's ordinary JWT — which is why the flow needs no server-side
 * session and no cookie.
 */
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2/oauth2")
@OpenApiHideFromPublicDocs
@Tag(name = "OAuth2 flow")
class OAuth2FlowController(
  private val authenticationFacade: AuthenticationFacade,
  private val oauth2ClientRegistry: OAuth2ClientRegistry,
  private val oauth2AuthorizationService: OAuth2AuthorizationService,
  private val projectService: ProjectService,
  private val organizationRoleService: OrganizationRoleService,
  private val organizationService: OrganizationService,
  private val securityService: SecurityService,
  private val oauth2IssuerResolver: OAuth2IssuerResolver,
) : IController {
  @PostMapping("/authorize")
  @Operation(summary = "Record the pending grant the consent screen will act on")
  @RateLimited(limit = 40, refillDurationInMs = 60_000)
  fun authorize(
    @RequestBody @Valid request: OAuth2AuthorizeRequest,
  ): OAuth2AuthorizeResultModel {
    val userId = authenticationFacade.authenticatedUser.id
    val client = oauth2ClientRegistry.find(request.clientId) ?: throw NotFoundException(Message.OAUTH_UNKNOWN_CLIENT)
    if (!client.allowsRedirectUri(request.redirectUri)) {
      throw BadRequestException(Message.OAUTH_REDIRECT_URI_NOT_REGISTERED)
    }

    val params =
      OAuth2AuthorizationService.AuthorizeParams(
        responseType = request.responseType.nullIfBlank,
        scope = request.scope.nullIfBlank,
        state = request.state.nullIfBlank,
        codeChallenge = request.codeChallenge.nullIfBlank,
        codeChallengeMethod = request.codeChallengeMethod.nullIfBlank,
        resource = request.resource.nullIfBlank,
      )
    val grant =
      try {
        oauth2AuthorizationService.startAuthorization(
          userId,
          client,
          request.redirectUri,
          params,
          request.project.nullIfBlank,
        )
      } catch (e: OAuth2Error) {
        return OAuth2AuthorizeResultModel(
          consentState = null,
          redirectUrl = OAuth2Redirects.error(request.redirectUri, e, oauth2IssuerResolver.issuerUrl, params.state),
        )
      }
    return OAuth2AuthorizeResultModel(consentState = grant.consentState, redirectUrl = null)
  }

  @GetMapping("/consent-info")
  @Operation(summary = "Describe the app, capabilities and project being requested, for the consent screen")
  @RateLimited(limit = 40, refillDurationInMs = 60_000)
  fun consentInfo(
    @RequestParam state: String,
  ): ConsentInfoModel {
    val grant =
      oauth2AuthorizationService.findOwnPendingByConsentState(
        state,
        authenticationFacade.authenticatedUser.id,
      )
    val cimd = oauth2ClientRegistry.findCimd(grant.clientId)
    val client =
      cimd?.client
        ?: oauth2ClientRegistry.findForExistingGrant(grant.clientId)
        ?: throw NotFoundException(Message.OAUTH_UNKNOWN_CLIENT)
    val scopes = grant.requestedScopeValues
    val organizationScopes = scopes.filter { OAuth2Scopes.find(it) in OAuth2Scopes.ORGANIZATION }
    val requestedProjectId = grant.projectHint
    return ConsentInfoModel(
      appName = client.name,
      scopes = scopes,
      requiredScopes = client.requiredScopes.map { it.value }.filter { it in scopes && it !in organizationScopes },
      organizationScopes = organizationScopes,
      organizationScopesByRole =
        OrganizationRoleType.entries.associateWith { role ->
          organizationScopes.filter { OAuth2Scopes.find(it) in role.availableScopes }
        },
      project = requestedProjectId?.let { hintedProject(it) },
      requestedProjectId = requestedProjectId,
      verified = client.verified,
      redirectsToLocalApp = OAuth2Client.redirectsToLocalApp(grant.redirectUri),
      redirectHost = OAuth2Client.redirectHost(grant.redirectUri).takeIf { client.hasMetadataDocument },
      clientOrigin = cimd?.clientOrigin,
    )
  }

  @PostMapping("/consent")
  @Operation(summary = "Approve (or, with no scopes, deny) the pending grant")
  @RequiresSuperAuthentication
  fun consent(
    @RequestBody @Valid request: OAuth2ConsentRequest,
  ): OAuth2RedirectModel {
    val approved = request.scopes.orEmpty().flatMap { OAuth2Scopes.splitScopeString(it) }
    val userId = authenticationFacade.authenticatedUser.id
    val resolved = resolveDecision(request, userId, approved)
    val target =
      when (resolved) {
        is OAuth2AuthorizationService.ResolvedConsent.Granted ->
          OAuth2Redirects.code(
            resolved.redirectUri,
            resolved.code,
            oauth2IssuerResolver.issuerUrl,
            resolved.clientState,
          )
        is OAuth2AuthorizationService.ResolvedConsent.Refused ->
          OAuth2Redirects.error(
            resolved.redirectUri,
            resolved.error,
            oauth2IssuerResolver.issuerUrl,
            resolved.clientState,
          )
      }
    return OAuth2RedirectModel(target)
  }

  private fun hintedProject(projectId: Long): OAuth2ProjectModel? {
    val project = accessibleProject(projectId) ?: return null
    val organizationId = project.organizationOwnerId
    return OAuth2ProjectModel(
      id = project.id,
      name = project.name,
      organizationId = organizationId,
      organizationName = organizationService.get(organizationId).name,
      organizationRole = organizationRoleService.findType(authenticationFacade.authenticatedUser.id, organizationId),
    )
  }

  private fun resolveDecision(
    request: OAuth2ConsentRequest,
    userId: Long,
    approved: List<String>,
  ): OAuth2AuthorizationService.ResolvedConsent {
    if (approved.isEmpty()) return oauth2AuthorizationService.denyConsent(request.state, userId)
    val projectIds = requireAccessibleSelection(requireProjectSelection(request))
    request.organizationId?.let { requireOrganizationSelection(it, projectIds, userId) }
    return oauth2AuthorizationService.approveConsent(
      request.state,
      userId,
      approved,
      projectIds,
      request.organizationId ?: owningOrganizationOfOrganizationScopes(approved, projectIds),
    )
  }

  private fun owningOrganizationOfOrganizationScopes(
    approved: List<String>,
    projectIds: List<Long>?,
  ): Long? {
    if (projectIds == null || approved.none { scope -> OAuth2Scopes.ORGANIZATION.any { it.value == scope } }) {
      return null
    }
    return projectService.findDto(projectIds.single())?.organizationOwnerId
  }

  private fun requireOrganizationSelection(
    organizationId: Long,
    projectIds: List<Long>?,
    userId: Long,
  ) {
    if (!organizationRoleService.canUserViewStrictOrPublic(userId, organizationId)) {
      throw PermissionException(Message.USER_CANNOT_VIEW_THIS_ORGANIZATION)
    }
    if (projectIds.orEmpty().any { projectService.findDto(it)?.organizationOwnerId != organizationId }) {
      throw BadRequestException(Message.OAUTH_PROJECT_NOT_IN_ORGANIZATION)
    }
  }

  private fun requireProjectSelection(request: OAuth2ConsentRequest): Long? {
    if (request.projectScope == null) throw BadRequestException(Message.OAUTH_PROJECT_SCOPE_REQUIRED)
    if (request.projectScope == OAuth2ConsentRequest.ProjectScope.ALL_PROJECTS) return null
    return request.projectId ?: throw BadRequestException(Message.OAUTH_PROJECT_REQUIRED)
  }

  private fun requireAccessibleSelection(projectId: Long?): List<Long>? {
    if (projectId == null) return null
    if (accessibleProject(projectId) == null) throw PermissionException()
    return listOf(projectId)
  }

  // Existence first: the permission lookup 404s a missing project, which would 404 the consent screen on a stale hint.
  private fun accessibleProject(projectId: Long): ProjectDto? {
    val dto = projectService.findDto(projectId) ?: return null
    if (securityService.getCurrentPermittedScopes(projectId).isEmpty()) return null
    return dto
  }
}
