package io.tolgee.service.dataImport

import io.tolgee.activity.data.RevisionType
import io.tolgee.activity.iterceptor.InterceptedEventsManager
import io.tolgee.constants.Message
import io.tolgee.dtos.CreateScreenshotResult
import io.tolgee.dtos.request.KeyDefinitionDto
import io.tolgee.dtos.request.ScreenshotInfoDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.Screenshot
import io.tolgee.model.key.Key
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.service.ImageUploadService
import io.tolgee.service.key.ScreenshotService
import io.tolgee.service.security.SecurityService
import io.tolgee.util.nullIfEmpty
import org.springframework.context.ApplicationContext

class ScreenshotImporter(
  applicationContext: ApplicationContext,
) {
  private val imageUploadService = applicationContext.getBean(ImageUploadService::class.java)
  private val securityService = applicationContext.getBean(SecurityService::class.java)
  private val screenshotService = applicationContext.getBean(ScreenshotService::class.java)
  private val interceptedEventsManager = applicationContext.getBean(InterceptedEventsManager::class.java)

  private val screenshotsOfUnsavedKeys = mutableListOf<Pair<Screenshot, Key>>()

  fun importScreenshots(
    screenshots: List<ScreenshotToImport>,
    existingKeys: List<Key>,
    addKeyToSave: (namespace: String?, key: String) -> Key,
    newKeys: MutableList<Key>,
    projectId: Long,
  ) {
    if (screenshots.isEmpty()) {
      return
    }
    val uploadedImagesIds = screenshots.map { it.screenshot.uploadedImageId }
    val images = imageUploadService.find(uploadedImagesIds)
    securityService.checkImageUploadPermissions(projectId, images)
    val imagesById = images.associateBy { it.id }
    val createdScreenshots = mutableMapOf<Long, CreateScreenshotResult>()

    val locations = images.map { it.location }

    val allReferences =
      screenshotService
        .getKeyScreenshotReferences(
          existingKeys,
          locations,
        ).toMutableList()

    val referencesToDelete = mutableListOf<KeyScreenshotReference>()
    val referencedKeys = mutableListOf<Key>()

    screenshots.forEach {
      val screenshot = it.screenshot
      val namespace = it.key.namespace?.nullIfEmpty
      val isRequestedKey = { key: Key -> key.name == it.key.name && key.namespace?.name == namespace }
      val key =
        newKeys.find(isRequestedKey)
          ?: existingKeys.find(isRequestedKey)
          ?: addKeyToSave(namespace, it.key.name)

      val image =
        imagesById[screenshot.uploadedImageId]
          ?: throw NotFoundException(Message.ONE_OR_MORE_IMAGES_NOT_FOUND)
      val screenshotResult =
        createdScreenshots.getOrPut(image.id) {
          val isKeySaved = key.id != 0L
          val result = screenshotService.saveScreenshot(image, activityKey = key.takeIf { isKeySaved })
          if (!isKeySaved) screenshotsOfUnsavedKeys.add(result.screenshot to key)
          result
        }
      val info = ScreenshotInfoDto(screenshot.text, screenshot.positions)
      screenshotService.setDescription(screenshotResult.screenshot, screenshot.description)

      screenshotService.addReference(
        key = key,
        screenshot = screenshotResult.screenshot,
        info = info,
        originalDimension = screenshotResult.originalDimension,
        targetDimension = screenshotResult.targetDimension,
        raisesBranchRevision = false,
      )
      referencedKeys.add(key)

      val toDelete =
        allReferences.filter { reference ->
          reference.key.id == key.id &&
            reference.screenshot.location == screenshotResult.screenshot.location
        }
      referencesToDelete.addAll(toDelete)
    }

    screenshotService.raiseBranchRevisions(referencedKeys)
    screenshotService.removeScreenshotReferences(referencesToDelete)
  }

  fun logKeysOfNewScreenshots() {
    screenshotsOfUnsavedKeys.forEach { (screenshot, key) ->
      check(key.id != 0L) { "The key must be saved before its screenshot is logged" }
      screenshot.activityKey = key
      interceptedEventsManager.logEntity(screenshot, RevisionType.ADD)
    }
    screenshotsOfUnsavedKeys.clear()
  }

  companion object {
    data class ScreenshotToImport(
      val key: KeyDefinitionDto,
      val screenshot: KeyScreenshotDto,
    )
  }
}
