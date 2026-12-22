package io.tolgee.api.v2.controllers.keys

import io.tolgee.activity.ActivityHolder
import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.api.v2.controllers.KeyScreenshotFacade
import io.tolgee.component.KeyComplexEditHelper
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.queryResults.KeyView
import io.tolgee.dtos.request.key.ComplexEditKeyDto
import io.tolgee.dtos.request.key.EditKeyDto
import io.tolgee.dtos.request.key.KeyScreenshotsByNameDto
import io.tolgee.dtos.request.translation.ImportKeysDto
import io.tolgee.dtos.request.validators.exceptions.ValidationException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.hateoas.key.KeyWithDataModel
import io.tolgee.model.key.Key
import io.tolgee.security.ProjectHolder
import io.tolgee.service.bigMeta.BigMetaService
import io.tolgee.service.key.KeySearchResultView
import io.tolgee.service.key.KeyService
import io.tolgee.service.language.LanguageService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.security.SecurityService
import io.tolgee.util.getSafeNamespace
import io.tolgee.util.withoutSort
import jakarta.validation.Validator
import org.springframework.context.ApplicationContext
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class KeyFacade(
  private val keyService: KeyService,
  private val securityService: SecurityService,
  private val projectHolder: ProjectHolder,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val validator: Validator,
  private val keyScreenshotFacade: KeyScreenshotFacade,
  private val bigMetaService: BigMetaService,
  private val languageService: LanguageService,
  private val applicationContext: ApplicationContext,
  private val activityHolder: ActivityHolder,
) : McpFacade {
  fun getPaged(
    branch: String?,
    pageable: Pageable,
    tag: String? = null,
    screenshotId: Long? = null,
  ): Page<KeyView> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    return keyService.getPaged(projectHolder.project.id, branch, pageable, tag, screenshotId)
  }

  fun getView(id: Long): KeyView = keyService.getView(projectHolder.project.id, id)

  fun searchKeys(
    search: String,
    languageTag: String?,
    branch: String?,
    pageable: Pageable,
    tag: String? = null,
  ): Page<KeySearchResultView> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    languageTag?.let {
      securityService.checkLanguageViewPermissionByTag(projectHolder.project.id, listOf(it))
    }
    projectHolder.projectEntity.baseLanguage?.let {
      securityService.checkLanguageViewPermissionByTag(projectHolder.project.id, listOf(it.tag))
    }
    return keyService.searchKeys(
      search = search,
      languageTag = languageTag,
      project = projectHolder.project,
      branch = branch,
      tag = tag,
      pageable = pageable.withoutSort,
    )
  }

  /**
   * Screenshots and related keys are stored in the transaction that creates the keys: auto-translation is
   * scheduled when that transaction commits and is not redone when context is added afterwards.
   */
  @Transactional
  fun importKeys(
    dto: ImportKeysDto,
    branch: String?,
    checkNamespaceFeature: Boolean = false,
    ignoreImportAutoTranslateSetting: Boolean = false,
  ): List<Key> {
    validator.checkValid(dto)
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val project = projectHolder.projectEntity
    securityService.checkBranchModify(project, branch)
    if (checkNamespaceFeature) dto.keys.forEach { checkNamespaceFeature(getSafeNamespace(it.namespace)) }
    val screenshots =
      dto.keys
        .filter { !it.screenshots.isNullOrEmpty() }
        .map { KeyScreenshotsByNameDto(it.name, it.namespace, it.screenshots!!) }
    if (screenshots.isNotEmpty()) {
      securityService.checkScreenshotsUploadPermission(project.id)
    }
    val relatedKeyGroups = dto.relatedKeysInOrder.orEmpty().filter { it.isNotEmpty() }
    if (relatedKeyGroups.isNotEmpty()) {
      relatedKeyGroups.flatten().forEach { validator.checkValid(it) }
      securityService.checkBigMetaUploadPermission(project.id)
    }

    activityHolder.activityRevision.ignoreImportAutoTranslateSetting = ignoreImportAutoTranslateSetting
    val created = keyService.importKeys(dto.keys, project, branch)
    keyScreenshotFacade.addUploadedImages(screenshots, branch)
    relatedKeyGroups.forEach { group ->
      bigMetaService.store(group.map { it.copy(branch = it.branch ?: branch) }.toMutableList(), project)
    }
    return created
  }

  fun find(
    name: String,
    namespace: String?,
    branch: String?,
  ): Key? {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    return keyService.find(projectHolder.project.id, name, getSafeNamespace(namespace), branch)
  }

  fun get(
    name: String,
    namespace: String?,
    branch: String?,
  ): Key = find(name, namespace, branch) ?: throw NotFoundException(Message.KEY_NOT_FOUND, name)

  fun edit(
    id: Long,
    dto: EditKeyDto,
  ): Key {
    validator.checkValid(dto)
    val key = keyService.findOptional(id).orElseThrow { NotFoundException() }
    keyService.checkInProject(key, projectHolder.project.id)
    checkNamespaceFeature(dto.namespace)
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, dto.branch)
    return keyService.edit(id, dto)
  }

  fun complexEdit(
    id: Long,
    dto: ComplexEditKeyDto,
  ): KeyWithDataModel {
    validator.checkValid(dto)
    checkNamespaceFeature(dto.namespace)
    return KeyComplexEditHelper.edit(applicationContext, id, dto)
  }

  @Transactional
  fun restore(
    name: String,
    namespace: String?,
    branch: String?,
  ): Key {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val key =
      keyService.findLastTrashed(projectHolder.project.id, name, getSafeNamespace(namespace), branch)
        ?: throw NotFoundException(Message.KEY_NOT_FOUND)
    securityService.checkBranchModify(key)
    return keyService.restoreKey(projectHolder.project.id, key.id)
  }

  @Transactional
  fun setDisabledLanguages(
    keyId: Long,
    languageTags: List<String>,
  ): List<String> {
    val projectId = projectHolder.project.id
    val languages = languageService.getEntitiesByTags(languageTags, projectId)
    return keyService.setDisabledLanguages(projectId, keyId, languages.map { it.id }).map { it.tag }
  }

  fun delete(ids: Set<Long>) {
    keyService.findAllWithProjectsAndMetas(ids).forEach {
      keyService.checkInProject(it, projectHolder.project.id)
      securityService.checkBranchModify(it)
    }
    keyService.softDeleteMultiple(ids)
  }

  fun getByNames(
    keyNames: List<String>,
    namespace: String?,
    branch: String?,
  ): List<Key> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val (keys, notFound) =
      keyService.resolveKeysByName(projectHolder.project.id, keyNames, getSafeNamespace(namespace), branch)
    if (notFound.isNotEmpty()) throw NotFoundException(Message.KEY_NOT_FOUND, notFound)
    return keys
  }

  fun checkNamespaceFeature(namespace: String?) {
    if (projectHolder.projectEntity.useNamespaces) return
    if (namespace == null) return
    throw ValidationException(Message.NAMESPACE_CANNOT_BE_USED_WHEN_FEATURE_IS_DISABLED)
  }
}
