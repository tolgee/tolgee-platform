package io.tolgee.api.v2.controllers

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.isAdmin
import io.tolgee.dtos.request.apiKey.CreateApiKeyDto
import io.tolgee.dtos.request.apiKey.RegenerateApiKeyDto
import io.tolgee.dtos.request.apiKey.V2EditApiKeyDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.exceptions.ProjectNotFoundException
import io.tolgee.hateoas.apiKey.ApiKeyModel
import io.tolgee.hateoas.apiKey.ApiKeyModelAssembler
import io.tolgee.hateoas.apiKey.ApiKeyPermissionsModel
import io.tolgee.hateoas.apiKey.ApiKeyWithLanguagesModel
import io.tolgee.hateoas.apiKey.RevealedApiKeyModel
import io.tolgee.hateoas.apiKey.RevealedApiKeyModelAssembler
import io.tolgee.hateoas.project.SimpleProjectModelAssembler
import io.tolgee.model.ApiKey
import io.tolgee.model.enums.ProjectPermissionType
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiOrderExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.security.authentication.RequiresSuperAuthentication
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.project.ProjectService
import io.tolgee.service.security.ApiKeyService
import io.tolgee.service.security.PermissionService
import io.tolgee.service.security.SecurityService
import jakarta.validation.Valid
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.hateoas.PagedModel
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping("/v2")
@Tag(name = "API keys", description = "Manage Project API keys")
class ApiKeyController(
  private val apiKeyService: ApiKeyService,
  private val projectService: ProjectService,
  private val authenticationFacade: AuthenticationFacade,
  private val securityService: SecurityService,
  private val apiKeyModelAssembler: ApiKeyModelAssembler,
  private val revealedApiKeyModelAssembler: RevealedApiKeyModelAssembler,
  private val projectHolder: ProjectHolder,
  @Suppress("SpringJavaInjectionPointsAutowiringInspection")
  private val pagedResourcesAssembler: PagedResourcesAssembler<ApiKey>,
  private val permissionService: PermissionService,
  private val simpleProjectModelAssembler: SimpleProjectModelAssembler,
  private val projectFeatureGuard: ProjectFeatureGuard,
) {
  @PostMapping(path = ["/api-keys"])
  @Operation(summary = "Create API key", description = "Creates new API key with provided scopes")
  @RequiresSuperAuthentication
  @OpenApiOrderExtension(1)
  @RateLimited(
    limit = 30,
    refillDurationInMs = 3_600_000,
    bucketName = "api-key-create",
    pathVariablesToDiscriminate = 0,
  )
  fun create(
    @RequestBody @Valid
    dto: CreateApiKeyDto,
  ): RevealedApiKeyModel {
    val project = projectService.get(dto.projectId)
    if (!authenticationFacade.authenticatedUser.isAdmin()) {
      securityService.checkApiKeyScopes(dto.scopes, project)
    }
    return apiKeyService
      .create(
        userAccount = authenticationFacade.authenticatedUserEntity,
        scopes = dto.scopes,
        project = project,
        expiresAt = dto.expiresAt,
        description = dto.description,
      ).let {
        revealedApiKeyModelAssembler.toModel(it)
      }
  }

  @Operation(summary = "Get one API key", description = "Returns specific API key info")
  @GetMapping(path = ["/api-keys/{keyId:[0-9]+}"])
  @OpenApiOrderExtension(2)
  fun get(
    @PathVariable keyId: Long,
  ): ApiKeyModel {
    val apiKey = apiKeyService.findOptional(keyId).orElseThrow { NotFoundException() }
    if (apiKey.userAccount.id != authenticationFacade.authenticatedUser.id) {
      securityService.checkProjectPermission(apiKey.project.id, Scope.ADMIN)
    }
    return apiKey.let { apiKeyModelAssembler.toModel(it) }
  }

  @GetMapping(path = ["/api-keys/current"])
  @Operation(
    summary = "Get current API key info",
    description =
      "Returns info the API key which user currently authenticated with. " +
        "Otherwise responds with 400 status code.",
  )
  @AllowApiAccess(AuthTokenType.ONLY_PAK)
  @OpenApiOrderExtension(3)
  fun getCurrent(): ApiKeyWithLanguagesModel {
    if (!authenticationFacade.isProjectApiKeyAuth) {
      throw BadRequestException(Message.INVALID_AUTHENTICATION_METHOD)
    }

    val apiKey = authenticationFacade.projectApiKeyEntity

    val permissionData =
      permissionService.getProjectPermissionData(
        apiKey.project.id,
        authenticationFacade.authenticatedUser.id,
      )

    val translateLanguageIds =
      permissionData.computedPermissions.translateLanguageIds.toNormalizedPermittedLanguageSet()

    return ApiKeyWithLanguagesModel(
      apiKeyModelAssembler.toModel(apiKey),
      permittedLanguageIds = translateLanguageIds,
      branchingEnabled = projectFeatureGuard.isFeatureEnabled(Feature.BRANCHING, apiKey.project),
    )
  }

  @Operation(summary = "Get all user's API keys")
  @GetMapping(path = ["/api-keys"])
  @OpenApiOrderExtension(4)
  fun allByUser(
    @AllowedSort("description", "createdAt", "updatedAt", "expiresAt", "lastUsedAt")
    pageable: Pageable,
    @RequestParam filterProjectId: Long?,
  ): PagedModel<ApiKeyModel> {
    return apiKeyService
      .getAllByUser(authenticationFacade.authenticatedUser.id, filterProjectId, pageable)
      .let { pagedResourcesAssembler.toModel(it, apiKeyModelAssembler) }
  }

  @GetMapping(path = ["/projects/{projectId:[0-9]+}/api-keys"])
  @Operation(summary = "Get all project API keys", description = "Returns all API keys for specified project")
  @RequiresProjectPermissions([Scope.ADMIN])
  @OpenApiOrderExtension(5)
  fun allByProject(
    @AllowedSort("description", "createdAt", "updatedAt", "expiresAt", "lastUsedAt") pageable: Pageable,
  ): PagedModel<ApiKeyModel> {
    return apiKeyService
      .getAllByProject(projectHolder.project.id, pageable)
      .let { pagedResourcesAssembler.toModel(it, apiKeyModelAssembler) }
  }

  @PutMapping(path = ["/api-keys/{apiKeyId:[0-9]+}"])
  @Operation(summary = "Update API key")
  @RequiresSuperAuthentication
  @OpenApiOrderExtension(6)
  fun update(
    @RequestBody @Valid
    dto: V2EditApiKeyDto,
    @PathVariable apiKeyId: Long,
  ): ApiKeyModel {
    val apiKey = apiKeyService.get(apiKeyId)
    checkOwnerOrProjectAdmin(apiKey)
    securityService.checkApiKeyScopes(dto.scopes, apiKey.project)
    apiKey.scopesEnum = dto.scopes.toMutableSet()
    return apiKeyService.editApiKey(apiKey, dto).let { apiKeyModelAssembler.toModel(it) }
  }

  @DeleteMapping(path = ["/api-keys/{apiKeyId:[0-9]+}"])
  @Operation(summary = "Delete API key")
  @RequiresSuperAuthentication
  @OpenApiOrderExtension(7)
  fun delete(
    @PathVariable apiKeyId: Long,
  ) {
    val apiKey = apiKeyService.findOptional(apiKeyId).orElseThrow { NotFoundException(Message.API_KEY_NOT_FOUND) }
    checkOwnerOrProjectAdmin(apiKey)
    apiKeyService.deleteApiKey(apiKey)
  }

  @GetMapping(path = ["/api-keys/current-permissions"])
  @Operation(
    summary = "Get current permission info",
    description = "Returns the current PAK, PAT or OAuth token permissions for current user, api-key and project",
  )
  @AllowApiAccess()
  fun getCurrentPermissions(
    @RequestParam
    @Parameter(
      description = "Required with a PAT, and with an OAuth token not bound to exactly one project",
    )
    projectId: Long?,
  ): ApiKeyPermissionsModel {
    // Outside the project-scoped paths: neither RequestContextService nor ProjectContextService runs here, so this
    // endpoint resolves the project itself and then has to ask whether the caller reaches it. A PAK and a
    // single-project OAuth token name their own project; a PAT and an all-projects token have to be told.
    val projectIdNotNull =
      when {
        authenticationFacade.isApiAuthentication ->
          projectId
            ?: authenticationFacade.implicitProjectId
            ?: throw BadRequestException(Message.NO_PROJECT_ID_PROVIDED)

        else -> throw BadRequestException(Message.INVALID_AUTHENTICATION_METHOD)
      }

    val permittedScopes = securityService.getCurrentPermittedScopes(projectIdNotNull)
    if (permittedScopes.isEmpty()) throw ProjectNotFoundException(projectIdNotNull)

    val permissionData =
      permissionService.getProjectPermissionData(
        projectIdNotNull,
        authenticationFacade.authenticatedUser.id,
      )

    val computed = permissionData.computedPermissions
    val project = projectService.get(projectIdNotNull)

    return ApiKeyPermissionsModel(
      projectIdNotNull,
      type = computed.type.takeIf { !authenticationFacade.isScopedCredential },
      translateLanguageIds = computed.translateLanguageIds.toNormalizedPermittedLanguageSet(),
      viewLanguageIds = computed.viewLanguageIds.toNormalizedPermittedLanguageSet(),
      stateChangeLanguageIds = computed.stateChangeLanguageIds.toNormalizedPermittedLanguageSet(),
      suggestLanguageIds = computed.suggestLanguageIds.toNormalizedPermittedLanguageSet(),
      suggestManageLanguageIds = computed.suggestManageLanguageIds.toNormalizedPermittedLanguageSet(),
      scopes = permittedScopes.toTypedArray(),
      userScopes = computed.expandedScopes,
      project = simpleProjectModelAssembler.toModel(project),
      suggestionsMode = project.suggestionsMode,
      translationProtection = project.translationProtection,
      userId = authenticationFacade.authenticatedUser.id,
    )
  }

  fun Set<Long>?.toNormalizedPermittedLanguageSet(): Set<Long>? {
    if (this.isNullOrEmpty()) {
      return null
    }
    return this.toSet()
  }

  @PutMapping(value = ["/api-keys/{apiKeyId:[0-9]+}/regenerate"])
  @Operation(
    summary = "Regenerates API key. It generates new API key value and updates its time of expiration.",
  )
  @RequiresSuperAuthentication
  @RateLimited(
    limit = 30,
    refillDurationInMs = 3_600_000,
    bucketName = "api-key-create",
    pathVariablesToDiscriminate = 0,
  )
  fun regenerate(
    @RequestBody @Valid
    dto: RegenerateApiKeyDto,
    @PathVariable apiKeyId: Long,
  ): RevealedApiKeyModel {
    if (apiKeyService.get(apiKeyId).userAccount.id != authenticationFacade.authenticatedUser.id) {
      throw PermissionException()
    }
    val regenerated = apiKeyService.regenerate(apiKeyId, dto.expiresAt)
    return revealedApiKeyModelAssembler.toModel(regenerated)
  }

  private fun checkOwnerOrProjectAdmin(apiKey: ApiKey) {
    try {
      securityService.checkProjectPermission(apiKey.project.id, Scope.ADMIN)
    } catch (e: PermissionException) {
      if (apiKey.userAccount.id != authenticationFacade.authenticatedUser.id) {
        throw e
      }
    }
  }

  @get:GetMapping(path = ["/api-keys/availableScopes"])
  @get:Operation(
    summary = "Returns API key scopes for every permission type",
    responses = [
      ApiResponse(
        responseCode = "200",
        content = [
          Content(
            mediaType = "application/json",
            schema =
              Schema(
                example = """
            {
              "TRANSLATE":[
                "translations.view",
                "translations.edit",
                "screenshots.view"
              ],
              "MANAGE":[
                "translations.view",
                "translations.edit",
                "keys.edit",
                "screenshots.view",
                "screenshots.upload",
                "screenshots.delete"
              ],
              "EDIT":[
                "translations.view",
                "translations.edit",
                "keys.edit",
                "screenshots.view",
                "screenshots.upload",
                "screenshots.delete"
              ],
              "VIEW":[
                "translations.view",
                "screenshots.view"
              ]
            }""",
              ),
          ),
        ],
      ),
    ],
  )
  @Deprecated(message = "Don't use this endpoint, it's useless.")
  val scopes: Map<String, List<String>> by lazy {
    ProjectPermissionType.entries
      .associate { it -> it.name to it.availableScopes.map { it.value }.toList() }
  }
}
