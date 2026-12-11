package io.tolgee.api.v2.controllers

import io.tolgee.api.mcp.McpFacade
import io.tolgee.api.mcp.checkValid
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.dtos.request.ScreenshotInfoDto
import io.tolgee.dtos.request.key.KeyScreenshotsByNameDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.hateoas.screenshot.ScreenshotModelAssembler
import io.tolgee.model.Screenshot
import io.tolgee.model.key.Key
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.security.ProjectHolder
import io.tolgee.service.ImageUploadService
import io.tolgee.service.key.KeyService
import io.tolgee.service.key.ScreenshotService
import io.tolgee.service.project.ProjectFeatureGuard
import io.tolgee.service.security.SecurityService
import io.tolgee.util.getSafeNamespace
import jakarta.validation.Validator
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile

@Service
class KeyScreenshotFacade(
  private val screenshotService: ScreenshotService,
  private val imageUploadService: ImageUploadService,
  private val keyService: KeyService,
  private val securityService: SecurityService,
  private val projectHolder: ProjectHolder,
  private val projectFeatureGuard: ProjectFeatureGuard,
  private val validator: Validator,
  private val screenshotModelAssembler: ScreenshotModelAssembler,
) : McpFacade {
  fun getFileUrl(filename: String): String = screenshotModelAssembler.fetchableFileUrl(filename)

  fun upload(
    keyId: Long,
    screenshot: MultipartFile,
    info: ScreenshotInfoDto?,
  ): Screenshot {
    imageUploadService.validateIsImage(screenshot)
    val key = keyService.findOptional(keyId).orElseThrow { NotFoundException() }
    keyService.checkInProject(key, projectHolder.project.id)
    securityService.checkBranchModify(key)
    return screenshotService.store(screenshot, key, info)
  }

  @Transactional
  fun addUploadedImages(
    items: List<KeyScreenshotsByNameDto>,
    branch: String?,
  ) {
    if (items.isEmpty()) return
    items.forEach { validator.checkValid(it) }
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val keysWithScreenshots =
      items.map { item ->
        val key = findKey(item.keyName, item.namespace, branch)
        securityService.checkBranchModify(key)
        key to item.screenshots
      }
    screenshotService.saveUploadedImagesForKeys(keysWithScreenshots)
  }

  @Transactional(readOnly = true)
  fun getReferences(
    keyName: String,
    namespace: String?,
    branch: String?,
  ): List<KeyScreenshotReference> = screenshotService.getAllKeyScreenshotReferences(findKey(keyName, namespace, branch))

  @Transactional
  fun remove(
    keyName: String,
    namespace: String?,
    branch: String?,
    screenshotIds: List<Long>,
  ) {
    val key = findKey(keyName, namespace, branch)
    securityService.checkBranchModify(key)
    val attached = screenshotService.getAllKeyScreenshotReferences(key).map { it.screenshot.id }
    if (!attached.containsAll(screenshotIds)) throw NotFoundException(Message.SCREENSHOT_NOT_OF_KEY)
    screenshotService.removeScreenshotReferencesById(key, screenshotIds)
  }

  @Transactional(readOnly = true)
  fun list(
    branch: String?,
    keyName: String?,
    namespace: String?,
    search: String?,
    pageable: Pageable,
  ): Page<Pair<Screenshot, List<Key>>> {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    val projectId = projectHolder.project.id
    val keyId = keyName?.let { findKey(it, namespace, branch).id }
    val page = screenshotService.findPagedInBranch(projectId, branch, keyId, search?.ifBlank { null }, pageable)
    // shortcut: loads every key of the listed screenshots, upgrade to a limited query if projects with thousands
    // of keys per page of screenshots show up
    val keysByScreenshotId =
      screenshotService
        .getReferencesInBranch(page.content.map { it.id }, projectId, branch)
        .groupBy({ it.screenshot.id }, { it.key })
    return page.map { it to keysByScreenshotId[it.id].orEmpty().sortedBy { key -> key.name } }
  }

  /**
   * @return the number of keys the screenshots were removed from
   */
  @Transactional
  fun delete(
    screenshotIds: Set<Long>,
    branch: String?,
  ): Int {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    securityService.checkBranchModify(projectHolder.projectEntity, branch)
    val references = screenshotService.getReferencesInBranch(screenshotIds, projectHolder.project.id, branch)
    if (references.map { it.screenshot.id }.toSet() != screenshotIds) throw NotFoundException()
    screenshotService.removeScreenshotReferences(references)
    return references.distinctBy { it.key.id }.size
  }

  private fun findKey(
    keyName: String,
    namespace: String?,
    branch: String?,
  ): Key {
    projectFeatureGuard.checkIfUsed(Feature.BRANCHING, branch)
    return keyService.find(projectHolder.project.id, keyName, getSafeNamespace(namespace), branch)
      ?: throw NotFoundException(Message.KEY_NOT_FOUND, keyName)
  }
}
