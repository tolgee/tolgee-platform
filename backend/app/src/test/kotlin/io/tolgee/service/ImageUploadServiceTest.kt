/*
 * Copyright (c) 2020. Tolgee
 */

package io.tolgee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.component.CurrentDateProvider
import io.tolgee.exceptions.FileStoreException
import io.tolgee.fixtures.generateImage
import io.tolgee.fixtures.withFixedThreadLocalRandomState
import io.tolgee.service.ImageUploadService.Companion.UPLOADED_IMAGES_STORAGE_FOLDER_NAME
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.io.InputStreamSource
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Date

class ImageUploadServiceTest : AbstractSpringTest() {
  val screenshotFile: InputStreamSource by lazy {
    generateImage(100, 100)
  }

  @Autowired
  lateinit var dateProvider: CurrentDateProvider

  @AfterEach
  fun cleanup() {
    dateProvider.forcedDate = null
  }

  @Test
  fun testCleanOldImages() {
    val user = dbPopulator.createUserIfNotExists("user")
    val storedOlder = imageUploadService.store(screenshotFile, user, null)
    Thread.sleep(1000)
    val storedNewer = imageUploadService.store(screenshotFile, user, null)

    dateProvider.forcedDate =
      Date.from(
        Instant
          .now()
          .plus(2, ChronoUnit.HOURS)
          .minus(500, ChronoUnit.MILLIS),
      )

    imageUploadService.cleanOldImages()
    val after = imageUploadService.find(listOf(storedNewer.id, storedOlder.id))
    assertThat(after).hasSize(1)
    assertThrows<FileStoreException> {
      fileStorage.readFile(
        UPLOADED_IMAGES_STORAGE_FOLDER_NAME + "/" + storedOlder.filenameWithExtension,
      )
    }
    assertThat(after[0].id).isEqualTo(storedNewer.id)
  }

  @Test
  fun `deletes all size variants of the image`() {
    val user = dbPopulator.createUserIfNotExists("user")
    val stored = imageUploadService.store(screenshotFile, user, null)
    val paths =
      listOf(stored.filenameWithExtension, stored.middleSizedWithExtension, stored.thumbnailFilenameWithExtension)
        .map { "$UPLOADED_IMAGES_STORAGE_FOLDER_NAME/$it" }
    assertThat(paths).allMatch { fileStorage.fileExists(it) }

    imageUploadService.delete(imageUploadService.find(listOf(stored.id)).single())

    assertThat(paths).noneMatch { fileStorage.fileExists(it) }
  }

  @Test
  fun `keeps the file when the deleting transaction rolls back`() {
    val user = dbPopulator.createUserIfNotExists("user")
    val stored = imageUploadService.store(screenshotFile, user, null)
    val path = UPLOADED_IMAGES_STORAGE_FOLDER_NAME + "/" + stored.filenameWithExtension

    assertThrows<IllegalStateException> {
      executeInNewTransaction {
        imageUploadService.delete(imageUploadService.find(listOf(stored.id)).single())
        throw IllegalStateException("roll back after delete")
      }
    }

    assertThat(fileStorage.readFile(path)).isNotEmpty
    assertThat(imageUploadService.find(listOf(stored.id))).hasSize(1)
  }

  @Test
  fun `generates unpredictable filename`() {
    val user = dbPopulator.createUserIfNotExists("user")

    fun storeAndGetFilename() =
      withFixedThreadLocalRandomState { imageUploadService.store(screenshotFile, user, null).filename }

    val filename = storeAndGetFilename()
    assertThat(filename).matches("[a-zA-Z0-9]{100}")
    assertThat(storeAndGetFilename()).isNotEqualTo(filename)
  }
}
