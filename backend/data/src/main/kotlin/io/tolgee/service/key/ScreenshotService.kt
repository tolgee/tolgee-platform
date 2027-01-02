/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.service.key

import io.tolgee.activity.data.RevisionType
import io.tolgee.activity.iterceptor.InterceptedEventsManager
import io.tolgee.component.fileStorage.FileStorage
import io.tolgee.component.fileStorage.deleteFilesAfterCommit
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.CreateScreenshotResult
import io.tolgee.dtos.request.ScreenshotInfoDto
import io.tolgee.dtos.request.key.KeyScreenshotDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.Screenshot
import io.tolgee.model.UploadedImage
import io.tolgee.model.key.Key
import io.tolgee.model.key.screenshotReference.KeyInScreenshotPosition
import io.tolgee.model.key.screenshotReference.KeyScreenshotReference
import io.tolgee.repository.KeyScreenshotReferenceRepository
import io.tolgee.repository.ScreenshotRepository
import io.tolgee.security.authentication.AuthenticationFacade
import io.tolgee.service.ImageUploadService
import io.tolgee.service.ImageUploadService.Companion.UPLOADED_IMAGES_STORAGE_FOLDER_NAME
import io.tolgee.util.ImageConverter
import jakarta.persistence.EntityManager
import org.hibernate.Hibernate
import org.springframework.core.io.InputStreamSource
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.awt.Dimension
import kotlin.math.roundToInt

@Service
class ScreenshotService(
  private val screenshotRepository: ScreenshotRepository,
  private val fileStorage: FileStorage,
  private val tolgeeProperties: TolgeeProperties,
  private val imageUploadService: ImageUploadService,
  private val authenticationFacade: AuthenticationFacade,
  private val entityManager: EntityManager,
  private val keyScreenshotReferenceRepository: KeyScreenshotReferenceRepository,
  private val interceptedEventsManager: InterceptedEventsManager,
) {
  companion object {
    const val SCREENSHOTS_STORAGE_FOLDER_NAME = "screenshots"
    const val MIDDLE_SIZED_MAX_DIMENSION = 600
    const val THUMBNAIL_MAX_DIMENSION = 200
    private const val DELETE_BATCH_SIZE = 10_000
  }

  @Transactional
  fun store(
    screenshotImage: InputStreamSource,
    key: Key,
    info: ScreenshotInfoDto?,
  ): Screenshot {
    if (getScreenshotsCountForKey(key) >= tolgeeProperties.maxScreenshotsPerKey) {
      throw BadRequestException(
        Message.MAX_SCREENSHOTS_EXCEEDED,
        listOf(tolgeeProperties.maxScreenshotsPerKey),
      )
    }

    val converter = ImageConverter(screenshotImage.inputStream)
    val image = converter.getImage()
    val middleSized = converter.getThumbnail(MIDDLE_SIZED_MAX_DIMENSION)
    val thumbnail = converter.getThumbnail(THUMBNAIL_MAX_DIMENSION)

    val screenshot =
      saveScreenshot(
        image.toByteArray(),
        middleSized.toByteArray(),
        thumbnail.toByteArray(),
        info?.location,
        converter.targetDimension,
        activityKey = key,
      )

    return addReference(
      key = key,
      screenshot = screenshot,
      info = info,
      originalDimension = converter.originalDimension,
      targetDimension = converter.targetDimension,
    )
  }

  fun addReference(
    key: Key,
    screenshot: Screenshot,
    info: ScreenshotInfoDto?,
    originalDimension: Dimension?,
    targetDimension: Dimension?,
  ): Screenshot {
    val reference = KeyScreenshotReference()
    reference.key = key
    reference.screenshot = screenshot
    reference.setInfo(info, originalDimension, targetDimension)
    entityManager.persist(reference)
    screenshot.keyScreenshotReferences.add(reference)
    key.keyScreenshotReferences.add(reference)
    return screenshot
  }

  private fun KeyScreenshotReference.setInfo(
    info: ScreenshotInfoDto?,
    originalDimension: Dimension?,
    newDimension: Dimension?,
  ) {
    info?.let {
      this.originalText = info.text
      it.positions?.forEach { positionDto ->
        val xRatio =
          newDimension
            ?.width
            ?.toDouble()
            ?.div(originalDimension?.width?.toDouble() ?: 1.0) ?: 1.0
        val yRatio =
          newDimension
            ?.height
            ?.toDouble()
            ?.div(originalDimension?.height?.toDouble() ?: 1.0) ?: 1.0
        positions = positions ?: mutableListOf()
        positions!!.add(
          KeyInScreenshotPosition(
            positionDto.x.adjustByRatio(xRatio),
            positionDto.y.adjustByRatio(yRatio),
            positionDto.width.adjustByRatio(xRatio),
            positionDto.height.adjustByRatio(yRatio),
          ),
        )
      }
    }
  }

  fun Int.adjustByRatio(ratio: Double): Int {
    return (this * ratio).roundToInt()
  }

  @Transactional
  fun saveUploadedImages(
    uploadedImageIds: Collection<Long>,
    key: Key,
  ): Map<Long, Screenshot> {
    val screenshots =
      uploadedImageIds.map {
        KeyScreenshotDto().apply { uploadedImageId = it }
      }
    return saveUploadedImages(screenshots, key)
  }

  /**
   * @return Map of uploaded image id and screenshot
   */
  fun saveUploadedImages(
    screenshots: List<KeyScreenshotDto>,
    key: Key,
  ): Map<Long, Screenshot> {
    val imageIds = screenshots.map { it.uploadedImageId }
    val images = imageUploadService.find(imageIds).associateBy { it.id }
    return screenshots
      .map { screenshotInfo ->
        val image =
          images[screenshotInfo.uploadedImageId]
            ?: throw NotFoundException(Message.ONE_OR_MORE_IMAGES_NOT_FOUND)

        if (authenticationFacade.authenticatedUser.id != image.userAccount.id) {
          throw PermissionException(Message.CURRENT_USER_DOES_NOT_OWN_IMAGE)
        }

        val info = ScreenshotInfoDto(screenshotInfo.text, screenshotInfo.positions)

        val (screenshot, originalDimension, targetDimension) = saveScreenshot(image, activityKey = key)
        setDescription(screenshot, screenshotInfo.description)

        addReference(key, screenshot, info, originalDimension, targetDimension)

        screenshotInfo.uploadedImageId to screenshot
      }.toMap()
  }

  /**
   * Creates and saves screenshot entity and the corresponding file
   */
  fun saveScreenshot(
    image: UploadedImage,
    activityKey: Key?,
  ): CreateScreenshotResult {
    val img =
      fileStorage
        .readFile(
          UPLOADED_IMAGES_STORAGE_FOLDER_NAME + "/" + image.filenameWithExtension,
        )
    val middleSized =
      fileStorage
        .readFile(
          UPLOADED_IMAGES_STORAGE_FOLDER_NAME + "/" + image.middleSizedWithExtension,
        )
    val thumbnail =
      fileStorage
        .readFile(
          UPLOADED_IMAGES_STORAGE_FOLDER_NAME + "/" + image.thumbnailFilenameWithExtension,
        )
    val screenshot =
      saveScreenshot(
        img,
        middleSized,
        thumbnail,
        image.location,
        Dimension(image.width, image.height),
        activityKey,
      )
    imageUploadService.delete(image)
    return CreateScreenshotResult(
      screenshot = screenshot,
      originalDimension = Dimension(image.originalWidth, image.originalHeight),
      targetDimension = Dimension(image.width, image.height),
    )
  }

  /**
   * Creates and saves screenshot entity and the corresponding file
   */
  fun saveScreenshot(
    image: ByteArray,
    middleSized: ByteArray,
    thumbnail: ByteArray,
    location: String?,
    dimension: Dimension,
    activityKey: Key? = null,
  ): Screenshot {
    val screenshot = Screenshot()
    screenshot.activityKey = activityKey
    screenshot.extension = "png"
    screenshot.location = location
    screenshot.width = dimension.width
    screenshot.height = dimension.height
    screenshotRepository.save(screenshot)
    storeFiles(screenshot, image, middleSized, thumbnail)
    return screenshot
  }

  fun setDescription(
    screenshot: Screenshot,
    description: String?,
  ) {
    if (description.isNullOrBlank()) return
    if (description.length > Screenshot.DESCRIPTION_MAX_LENGTH) {
      throw BadRequestException(Message.REQUEST_VALIDATION_ERROR, listOf("description"))
    }
    screenshot.description = description
    screenshotRepository.save(screenshot)
  }

  fun storeFiles(
    screenshot: Screenshot,
    image: ByteArray?,
    middleSized: ByteArray?,
    thumbnail: ByteArray?,
  ) {
    thumbnail?.let { fileStorage.storeFile(getScreenshotPath(screenshot.thumbnailFilename), it) }
    middleSized?.let { bytes ->
      screenshot.middleSizedFilename?.let { fileStorage.storeFile(getScreenshotPath(it), bytes) }
    }
    image?.let { fileStorage.storeFile(getScreenshotPath(screenshot.filename), it) }
  }

  @Transactional
  fun saveUploadedImagesForKeys(keyScreenshots: List<Pair<Key, List<KeyScreenshotDto>>>) {
    val allImageIds = keyScreenshots.flatMap { (_, screenshots) -> screenshots.map { it.uploadedImageId } }.distinct()
    val images = imageUploadService.find(allImageIds).associateBy { it.id }

    if (allImageIds.any { it !in images }) {
      throw NotFoundException(Message.ONE_OR_MORE_IMAGES_NOT_FOUND)
    }

    images.values.forEach { image ->
      if (authenticationFacade.authenticatedUser.id != image.userAccount.id) {
        throw PermissionException(Message.CURRENT_USER_DOES_NOT_OWN_IMAGE)
      }
    }

    checkScreenshotsPerKeyLimit(keyScreenshots)

    val keysWithScreenshot = keyScreenshots.flatMap { (key, screenshots) -> screenshots.map { key to it } }
    val createdScreenshots =
      images.mapValues { (id, image) ->
        val (firstKey, _) = keysWithScreenshot.first { (_, dto) -> dto.uploadedImageId == id }
        saveScreenshot(image, activityKey = firstKey)
      }

    keysWithScreenshot
      .groupBy { (key, dto) -> key.id to dto.uploadedImageId }
      .values
      .forEach { keyWithDtos ->
        val (key, _) = keyWithDtos.first()
        val dtos = keyWithDtos.map { (_, dto) -> dto }
        val saved = createdScreenshots.getValue(dtos.first().uploadedImageId)
        val mergedPositions = dtos.flatMap { it.positions ?: emptyList() }.ifEmpty { null }
        val info = ScreenshotInfoDto(dtos.firstNotNullOfOrNull { it.text }, mergedPositions)
        setDescription(saved.screenshot, dtos.firstNotNullOfOrNull { it.description })
        addReference(key, saved.screenshot, info, saved.originalDimension, saved.targetDimension)
      }
  }

  /** Must run before any image is converted: saveScreenshot writes screenshot files that a rollback does not remove. */
  private fun checkScreenshotsPerKeyLimit(keyScreenshots: List<Pair<Key, List<KeyScreenshotDto>>>) {
    val max = tolgeeProperties.maxScreenshotsPerKey
    keyScreenshots
      .groupBy { (key, _) -> key.id }
      .values
      .forEach { group ->
        val (key, _) = group.first()
        val newDistinctCount =
          group
            .flatMap { (_, screenshots) -> screenshots }
            .map { it.uploadedImageId }
            .distinct()
            .size
        if (getScreenshotsCountForKey(key) + newDistinctCount > max) {
          throw BadRequestException(
            Message.MAX_SCREENSHOTS_EXCEEDED,
            listOf(max),
          )
        }
      }
  }

  @Transactional
  fun findAll(key: Key): List<Screenshot> {
    return screenshotRepository.findAllByKey(key)
  }

  @Transactional
  fun removeScreenshotReference(
    key: Key,
    screenshot: Screenshot,
  ) {
    removeScreenshotReferences(key, listOf(screenshot))
  }

  @Transactional
  fun removeScreenshotReferences(
    key: Key,
    screenshots: List<Screenshot>,
  ) {
    removeScreenshotReferencesById(key, screenshots.map { it.id })
  }

  @Transactional
  fun removeScreenshotReferencesById(
    key: Key,
    screenshotIds: List<Long>?,
  ) {
    screenshotIds ?: return
    val references = keyScreenshotReferenceRepository.findAll(key, screenshotIds)
    removeScreenshotReferences(references)
  }

  @Transactional
  fun removeScreenshotReferences(references: List<KeyScreenshotReference>) {
    val removed = references.distinctBy { it.screenshot.id }
    removed.forEach { it.screenshot.activityKey = it.key }
    detachFromLoadedKeys(references)
    keyScreenshotReferenceRepository.deleteAll(references)
    val screenshots = removed.map { it.screenshot }
    val unused = findUnused(screenshots)
    delete(unused)
    (screenshots - unused).forEach {
      interceptedEventsManager.logEntity(Hibernate.unproxy(it, Screenshot::class.java), RevisionType.DEL)
    }
  }

  /** Hibernate cancels the deletion of a reference that a loaded key still lists, because the key cascades PERSIST. */
  private fun detachFromLoadedKeys(references: List<KeyScreenshotReference>) {
    references
      .filter { Hibernate.isInitialized(it.key.keyScreenshotReferences) }
      .forEach { it.key.keyScreenshotReferences.remove(it) }
  }

  @Transactional
  fun deleteUnused(screenshots: List<Screenshot>) {
    delete(findUnused(screenshots))
  }

  private fun findUnused(screenshots: List<Screenshot>): List<Screenshot> {
    if (screenshots.isEmpty()) return emptyList()
    val usedIds = keyScreenshotReferenceRepository.findUsedScreenshotIds(screenshots.map { it.id })
    return screenshots.filter { it.id !in usedIds }
  }

  private fun delete(screenshots: List<Screenshot>) {
    screenshots.forEach { screenshotRepository.deleteById(it.id) }
    deleteFiles(screenshots)
  }

  fun findByIdIn(ids: Collection<Long>): List<Screenshot> {
    return screenshotRepository.findAllById(ids)
  }

  fun findPagedInBranch(
    projectId: Long,
    branch: String?,
    keyId: Long?,
    search: String?,
    pageable: Pageable,
  ): Page<Screenshot> = screenshotRepository.findPagedInBranch(projectId, branch, keyId, search, pageable)

  fun getReferencesInBranch(
    screenshotIds: Collection<Long>,
    projectId: Long,
    branch: String?,
  ): List<KeyScreenshotReference> {
    if (screenshotIds.isEmpty()) return emptyList()
    return screenshotRepository.getReferencesInBranch(screenshotIds, projectId, branch)
  }

  fun find(id: Long): Screenshot? {
    return screenshotRepository.findById(id).orElse(null)
  }

  @Transactional
  fun deleteAllByProject(projectId: Long) {
    val screenshots = screenshotRepository.getAllByKeyProjectId(projectId)

    entityManager
      .createNativeQuery(
        """
      DELETE FROM key_screenshot_reference WHERE key_id IN (
        SELECT id FROM key WHERE project_id = :projectId
      )
    """,
      ).setParameter("projectId", projectId)
      .executeUpdate()

    deleteInBulk(screenshots)
  }

  @Transactional
  fun deleteAllByKeyId(keyId: Long) {
    deleteAllByKeyId(listOf(keyId))
  }

  @Transactional
  fun deleteAllByKeyId(keyIds: Collection<Long>) {
    val all = keyScreenshotReferenceRepository.getAllByKeyIdIn(keyIds)
    removeScreenshotReferences(all)
  }

  @Transactional
  fun deleteAllByBranch(branchId: Long) {
    val screenshots = screenshotRepository.findUsedOnlyInBranch(branchId)

    entityManager
      .createNativeQuery(
        """
      DELETE FROM key_screenshot_reference WHERE key_id IN (
        SELECT id FROM key WHERE branch_id = :branchId
      )
    """,
      ).setParameter("branchId", branchId)
      .executeUpdate()

    deleteInBulk(screenshots)
  }

  private fun deleteInBulk(screenshots: List<Screenshot>) {
    screenshots.chunked(DELETE_BATCH_SIZE).forEach { batch ->
      screenshotRepository.deleteAllByIdInBatch(batch.map { it.id })
    }
    deleteFiles(screenshots)
  }

  private fun deleteFiles(screenshots: List<Screenshot>) {
    val filePaths =
      screenshots
        .flatMap { listOfNotNull(it.filename, it.middleSizedFilename, it.thumbnailFilename) }
        .distinct()
        .map { getScreenshotPath(it) }
    fileStorage.deleteFilesAfterCommit(filePaths)
  }

  fun getScreenshotPath(filename: String): String {
    return "$SCREENSHOTS_STORAGE_FOLDER_NAME/$filename"
  }

  fun saveAll(screenshots: List<Screenshot>) {
    screenshotRepository.saveAll(screenshots)
  }

  fun getScreenshotsCountForKey(key: Key): Long {
    return screenshotRepository.countByKey(key)
  }

  fun getKeysWithScreenshots(ids: Collection<Long>): List<Key> {
    return screenshotRepository.getKeysWithScreenshots(ids)
  }

  fun saveAllReferences(data: List<KeyScreenshotReference>) {
    keyScreenshotReferenceRepository.saveAll(data)
  }

  fun getScreenshotsForKeys(keyIds: Collection<Long>): Map<Long, List<Screenshot>> {
    return this
      .getKeysWithScreenshots(keyIds)
      .associate { key ->
        key.id to
          key.keyScreenshotReferences
            .map { it.screenshot }
            .distinctBy { it.id }
      }
  }

  fun getKeyScreenshotReferences(
    importedKeys: List<Key>,
    locations: List<String?>,
  ): List<KeyScreenshotReference> {
    return screenshotRepository.getKeyScreenshotReferences(importedKeys, locations)
  }

  fun getAllKeyScreenshotReferences(key: Key): List<KeyScreenshotReference> {
    return screenshotRepository.getAllKeyScreenshotReferences(key)
  }
}
