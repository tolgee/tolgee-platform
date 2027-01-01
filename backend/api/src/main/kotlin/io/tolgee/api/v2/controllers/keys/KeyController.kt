package io.tolgee.api.v2.controllers.keys

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.tolgee.activity.RequestActivity
import io.tolgee.activity.data.ActivityType
import io.tolgee.api.v2.controllers.IController
import io.tolgee.configuration.sort.AllowedSort
import io.tolgee.configuration.sort.EndpointHandlesSort
import io.tolgee.constants.Feature
import io.tolgee.dtos.cacheable.LanguageDto
import io.tolgee.dtos.queryResults.KeyView
import io.tolgee.dtos.request.GetKeysRequestDto
import io.tolgee.dtos.request.SetDisabledLanguagesRequest
import io.tolgee.dtos.request.key.ComplexEditKeyDto
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.dtos.request.key.DeleteKeysDto
import io.tolgee.dtos.request.key.EditKeyDto
import io.tolgee.dtos.request.translation.ImportKeysDto
import io.tolgee.dtos.request.translation.importKeysResolvable.ImportKeysResolvableDto
import io.tolgee.hateoas.key.KeyImportResolvableResultModel
import io.tolgee.hateoas.key.KeyModel
import io.tolgee.hateoas.key.KeyModelAssembler
import io.tolgee.hateoas.key.KeySearchResultModelAssembler
import io.tolgee.hateoas.key.KeySearchSearchResultModel
import io.tolgee.hateoas.key.KeyWithDataModel
import io.tolgee.hateoas.key.KeyWithDataModelAssembler
import io.tolgee.hateoas.key.KeyWithScreenshotsModelAssembler
import io.tolgee.hateoas.language.LanguageModel
import io.tolgee.hateoas.language.LanguageModelAssembler
import io.tolgee.hateoas.screenshot.ScreenshotModelAssembler
import io.tolgee.model.Language
import io.tolgee.model.Project
import io.tolgee.model.enums.AssignableTranslationState
import io.tolgee.model.enums.Scope
import io.tolgee.openApiDocs.OpenApiHideFromPublicDocs
import io.tolgee.openApiDocs.OpenApiOrderExtension
import io.tolgee.security.ProjectHolder
import io.tolgee.security.authentication.AllowApiAccess
import io.tolgee.security.authentication.ReadOnlyOperation
import io.tolgee.security.authorization.RequiresProjectPermissions
import io.tolgee.service.key.KeySearchResultView
import io.tolgee.service.key.KeyService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.security.SecurityService
import jakarta.validation.Valid
import org.springdoc.core.annotations.ParameterObject
import org.springframework.context.ApplicationContext
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PagedResourcesAssembler
import org.springframework.data.web.SortDefault
import org.springframework.hateoas.CollectionModel
import org.springframework.hateoas.PagedModel
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.CrossOrigin
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@Suppress("MVCPathVariableInspection")
@RestController
@CrossOrigin(origins = ["*"])
@RequestMapping(
  value = [
    "/v2/projects/{projectId:[0-9]+}/keys",
    "/v2/projects/keys",
  ],
)
@OpenApiOrderExtension(3)
@KeysDocsTag
class KeyController(
  private val keyService: KeyService,
  private val keyFacade: KeyFacade,
  private val projectHolder: ProjectHolder,
  private val keyModelAssembler: KeyModelAssembler,
  private val keyWithDataModelAssembler: KeyWithDataModelAssembler,
  private val securityService: SecurityService,
  private val applicationContext: ApplicationContext,
  @Suppress("SpringJavaInjectionPointsAutowiringInspection")
  private val keyPagedResourcesAssembler: PagedResourcesAssembler<KeyView>,
  private val keySearchResultModelAssembler: KeySearchResultModelAssembler,
  @Suppress("SpringJavaInjectionPointsAutowiringInspection")
  private val pagedResourcesAssembler: PagedResourcesAssembler<KeySearchResultView>,
  private val screenshotModelAssembler: ScreenshotModelAssembler,
  private val keyWithScreenshotsModelAssembler: KeyWithScreenshotsModelAssembler,
  private val languageModelAssembler: LanguageModelAssembler,
  private val projectFeatureGuard: ProjectFeatureGuard,
) : IController {
  @PostMapping(value = ["/create", ""])
  @Operation(summary = "Create new key")
  @ResponseStatus(HttpStatus.CREATED)
  @RequestActivity(ActivityType.CREATE_KEY)
  @RequiresProjectPermissions([Scope.KEYS_CREATE])
  @AllowApiAccess
  @OpenApiOrderExtension(1)
  @OpenApiHideFromPublicDocs(
    paths = [
      // inconsistent REST path
      "/v2/projects/{projectId:[0-9]+}/keys/create",
    ],
  )
  fun create(
    @RequestBody @Valid
    dto: CreateKeyDto,
  ): ResponseEntity<KeyWithDataModel> {
    checkScreenshotUploadPermissions(dto)
    checkTranslatePermission(dto)
    checkCanStoreBigMeta(dto)
    checkStateChangePermission(dto)
    keyFacade.checkNamespaceFeature(dto.namespace)
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, dto.branch)
    securityService.checkBranchModify(projectHolder.projectEntity, dto.branch)
    val key = keyService.create(projectHolder.projectEntity, dto)
    return ResponseEntity(keyWithDataModelAssembler.toModel(key), HttpStatus.CREATED)
  }

  @GetMapping(value = ["{id}"])
  @Transactional
  @Operation(summary = "Get one key")
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @AllowApiAccess
  @OpenApiOrderExtension(2)
  fun get(
    @PathVariable
    id: Long,
  ): KeyModel {
    val key = keyFacade.getView(id)
    return keyModelAssembler.toModel(key)
  }

  @GetMapping(value = [""])
  @Transactional
  @Operation(summary = "Get all keys")
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @AllowApiAccess
  @OpenApiOrderExtension(3)
  fun getAll(
    @ParameterObject
    @SortDefault("id")
    @AllowedSort("name", "createdAt")
    pageable: Pageable,
    @RequestParam
    branch: String? = null,
  ): PagedModel<KeyModel> {
    val data = keyFacade.getPaged(branch, pageable)
    return keyPagedResourcesAssembler.toModel(data, keyModelAssembler)
  }

  @PutMapping(value = ["/{id}"])
  @Operation(summary = "Edit key name")
  @RequestActivity(ActivityType.KEY_NAME_EDIT)
  @RequiresProjectPermissions([Scope.KEYS_EDIT])
  @AllowApiAccess
  @OpenApiOrderExtension(4)
  fun edit(
    @PathVariable
    id: Long,
    @RequestBody @Valid
    dto: EditKeyDto,
  ): KeyModel {
    val key = keyFacade.edit(id, dto)
    val view =
      KeyView(
        key.id,
        key.name,
        key.namespace?.name,
        key.keyMeta?.description,
        key.keyMeta?.custom,
        key.branch?.name,
        usageContext = key.keyMeta?.usageContext,
      )
    return keyModelAssembler.toModel(view)
  }

  @DeleteMapping(value = ["/{ids:[0-9,]+}"])
  @Transactional
  @Operation(summary = "Delete one or multiple keys")
  @RequestActivity(ActivityType.KEY_SOFT_DELETE)
  @RequiresProjectPermissions([Scope.KEYS_DELETE])
  @AllowApiAccess
  @OpenApiOrderExtension(5)
  fun delete(
    @PathVariable ids: Set<Long>,
  ) {
    keyFacade.delete(ids)
  }

  @PutMapping(value = ["/{id}/complex-update"])
  @Operation(
    summary = "Edit key and related data",
    description = "Edits key name, translations, tags, screenshots, and other data",
  )
  @RequiresProjectPermissions([Scope.KEYS_VIEW]) // Security: edits are checked in KeyComplexEditHelper
  @AllowApiAccess
  fun complexEdit(
    @PathVariable
    id: Long,
    @RequestBody @Valid
    dto: ComplexEditKeyDto,
  ): KeyWithDataModel {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, dto.branch)
    return keyFacade.complexEdit(id, dto)
  }

  @DeleteMapping(value = [""])
  @Transactional
  @Operation(
    summary = "Delete one or multiple keys (post)",
    description =
      "Delete one or multiple keys by their IDs in request body. Useful for larger requests" +
        " esxceeding allowed URL length.",
  )
  @RequestActivity(ActivityType.KEY_SOFT_DELETE)
  @RequiresProjectPermissions([Scope.KEYS_DELETE])
  @AllowApiAccess
  fun delete(
    @RequestBody @Valid
    dto: DeleteKeysDto,
  ) {
    delete(dto.ids.toSet())
  }

  @PostMapping("/import")
  @Operation(
    summary = "Import keys",
    description =
      "Imports new keys with translations. If key already exists, its translations and tags" +
        " are not updated.",
  )
  @RequestActivity(ActivityType.IMPORT)
  @RequiresProjectPermissions([Scope.KEYS_CREATE]) // Security: language translate permissions are handled in service
  @AllowApiAccess
  fun importKeys(
    @RequestBody @Valid
    dto: ImportKeysDto,
    @RequestParam branch: String?,
  ) {
    keyFacade.importKeys(dto, branch)
  }

  @PostMapping("/import-resolvable")
  @Operation(
    summary = "Import keys (resolvable)",
    description = """
      Import's new keys with translations. Translations can be updated, when specified.\n\n
      DEPRECATED: Use /v2/projects/{projectId}/single-step-import-resolvable instead.
    """,
    deprecated = true,
  )
  @RequestActivity(ActivityType.IMPORT)
  @RequiresProjectPermissions([Scope.KEYS_VIEW]) // Security: import permissions are handled in service
  @AllowApiAccess
  fun importKeys(
    @RequestBody @Valid
    dto: ImportKeysResolvableDto,
    @RequestParam branch: String? = null,
  ): KeyImportResolvableResultModel {
    branchesModifiableByImport(dto, branch).forEach {
      projectFeatureGuard.checkIfUsed(Feature.BRANCHING, it)
      securityService.checkBranchModify(projectHolder.projectEntity, it)
    }
    val uploadedImageToScreenshotMap =
      keyService.importKeysResolvable(dto.keys, projectHolder.projectEntity, branch)
    val screenshots =
      uploadedImageToScreenshotMap.screenshots
        .map { (uploadedImageId, screenshot) ->
          uploadedImageId to screenshotModelAssembler.toModel(screenshot)
        }.toMap()

    val keys =
      uploadedImageToScreenshotMap.keys
        .map { key -> keyModelAssembler.toModel(key) }

    return KeyImportResolvableResultModel(keys, screenshots)
  }

  private fun branchesModifiableByImport(
    dto: ImportKeysResolvableDto,
    branch: String?,
  ): List<String?> {
    if (branch != null) return listOf(branch)
    val defaultBranch: String? = null
    return (dto.keys.map { it.branch } + defaultBranch).distinct()
  }

  @GetMapping("/search")
  @Operation(
    summary = "Search for keys",
    description =
      "This endpoint helps you to find desired key by keyName, " +
        "base translation or translation in specified language." +
        "\n\n" +
        "Sort is ignored for this request.",
  )
  @RequiresProjectPermissions([Scope.KEYS_VIEW, Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  fun searchForKey(
    @RequestParam
    @Parameter(description = "Search query")
    search: String,
    @RequestParam
    @Parameter(description = "Language to search in")
    languageTag: String? = null,
    @RequestParam
    branch: String? = null,
    @EndpointHandlesSort
    @ParameterObject pageable: Pageable,
  ): PagedModel<KeySearchSearchResultModel> {
    val result = keyFacade.searchKeys(search, languageTag, branch, pageable)
    return pagedResourcesAssembler.toModel(result, keySearchResultModelAssembler)
  }

  @PostMapping("/info")
  @Operation(
    summary = "Get key info",
    description =
      "Returns information about keys. (KeyData, Screenshots, Translation in specified language)" +
        "If key is not found, it's not included in the response.",
  )
  @ReadOnlyOperation
  @RequiresProjectPermissions([Scope.KEYS_VIEW, Scope.SCREENSHOTS_VIEW, Scope.TRANSLATIONS_VIEW])
  @AllowApiAccess
  fun getInfo(
    @RequestBody
    @Valid
    dto: GetKeysRequestDto,
    @RequestParam
    branch: String? = null,
  ): CollectionModel<KeyWithDataModel> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val projectId = projectHolder.project.id
    val viewableTags = securityService.filterViewPermissionByTag(projectId, dto.languageTags).toList()
    val result = keyService.getKeysInfo(dto.copy(languageTags = viewableTags), projectId, branch)
    return keyWithScreenshotsModelAssembler.toCollectionModel(result)
  }

  @GetMapping("/{id}/disabled-languages")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.KEYS_VIEW])
  @Operation(
    summary = "Get disabled languages",
    description = "Returns languages, in which key is disabled",
  )
  fun getDisabledLanguages(
    @PathVariable id: Long,
  ): CollectionModel<LanguageModel> {
    val languages = keyService.getDisabledLanguages(projectHolder.project.id, id)
    return languageModelAssembler.toCollectionModel(languages.toDtos())
  }

  @PutMapping("/{id}/disabled-languages")
  @AllowApiAccess
  @RequiresProjectPermissions([Scope.KEYS_EDIT])
  @Operation(
    summary = "Set disabled languages",
    description = "Sets languages, in which key is disabled",
  )
  fun setDisabledLanguages(
    @PathVariable id: Long,
    @RequestBody @Valid
    dto: SetDisabledLanguagesRequest,
  ): CollectionModel<LanguageModel> {
    val languages = keyService.setDisabledLanguages(projectHolder.project.id, id, dto.languageIds)
    return languageModelAssembler.toCollectionModel(languages.toDtos())
  }

  private fun List<Language>.toDtos(): List<LanguageDto> {
    val baseLanguage = projectHolder.projectEntity.baseLanguage
    return this.map { LanguageDto.fromEntity(it, baseLanguage?.id ?: 0) }
  }

  private fun Project.checkScreenshotsUploadPermission() {
    securityService.checkScreenshotsUploadPermission(this.id)
  }

  private fun checkCanStoreBigMeta(dto: CreateKeyDto) {
    if (!dto.relatedKeysInOrder.isNullOrEmpty()) {
      securityService.checkBigMetaUploadPermission(projectHolder.project.id)
    }
  }

  private fun checkTranslatePermission(dto: CreateKeyDto) {
    dto.translations?.filterValues { !it.isNullOrEmpty() }?.keys?.let { languageTags ->
      if (languageTags.isNotEmpty()) {
        securityService.checkLanguageTranslatePermissionByTag(projectHolder.project.id, languageTags)
      }
    }
  }

  private fun checkStateChangePermission(dto: CreateKeyDto) {
    dto.states?.filterValues { it != AssignableTranslationState.TRANSLATED }?.keys?.let { languageTags ->
      if (languageTags.isNotEmpty()) {
        securityService.checkLanguageStateChangePermissionsByTag(projectHolder.project.id, languageTags)
      }
    }
  }

  private fun checkScreenshotUploadPermissions(dto: CreateKeyDto) {
    if (dto.screenshotUploadedImageIds != null || !dto.screenshots.isNullOrEmpty()) {
      projectHolder.projectEntity.checkScreenshotsUploadPermission()
    }
  }
}
