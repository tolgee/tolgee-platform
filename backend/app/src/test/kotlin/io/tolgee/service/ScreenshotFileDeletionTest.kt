package io.tolgee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.generateImage
import io.tolgee.model.Screenshot
import io.tolgee.model.key.Key
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired

class ScreenshotFileDeletionTest : AbstractSpringTest() {
  @Autowired
  private lateinit var projectHardDeletingService: ProjectHardDeletingService

  private lateinit var testData: BaseTestData
  private lateinit var key: Key
  private lateinit var otherKey: Key

  @BeforeEach
  fun setup() {
    testData = BaseTestData()
    key = testData.projectBuilder.addKey(keyName = "key").self
    otherKey = testData.projectBuilder.addKey(keyName = "other key").self
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `removing the last reference deletes all files`() {
    val screenshot = storeScreenshot()

    executeInNewTransaction { screenshotService.removeScreenshotReferencesById(key, listOf(screenshot.id)) }

    screenshot.assertDeletedWithFiles()
  }

  @Test
  fun `a screenshot used by another key keeps its files`() {
    val screenshot = storeScreenshot()
    executeInNewTransaction {
      val sharedScreenshot = screenshotService.find(screenshot.id)!!
      screenshotService.addReference(keyService.get(otherKey.id), sharedScreenshot, null, null, null)
    }

    executeInNewTransaction { screenshotService.removeScreenshotReferencesById(key, listOf(screenshot.id)) }

    screenshot.assertKeptWithFiles()
  }

  @Test
  fun `rolling back the removal keeps the files`() {
    val screenshot = storeScreenshot()

    assertThrows<IllegalStateException> {
      executeInNewTransaction {
        screenshotService.removeScreenshotReferencesById(key, listOf(screenshot.id))
        throw IllegalStateException("roll back")
      }
    }

    screenshot.assertKeptWithFiles()
  }

  @Test
  fun `hard deleting a key deletes the files`() {
    val screenshot = storeScreenshot()

    keyService.hardDeleteMultiple(listOf(key.id))

    screenshot.assertDeletedWithFiles()
  }

  @Test
  fun `hard deleting a project deletes the screenshots and their files`() {
    val screenshot = storeScreenshot()

    executeInNewTransaction(platformTransactionManager) {
      projectHardDeletingService.hardDeleteProject(projectService.get(testData.projectBuilder.self.id))
    }

    screenshot.assertDeletedWithFiles()
  }

  @Test
  fun `rolling back a project deletion keeps the files`() {
    val screenshot = storeScreenshot()

    assertThrows<IllegalStateException> {
      executeInNewTransaction(platformTransactionManager) {
        projectHardDeletingService.hardDeleteProject(projectService.get(testData.projectBuilder.self.id))
        throw IllegalStateException("roll back")
      }
    }

    screenshot.assertKeptWithFiles()
  }

  private fun storeScreenshot(): Screenshot =
    executeInNewTransaction { screenshotService.store(generateImage(100, 100), keyService.get(key.id), null) }
      .also { screenshot -> screenshot.filePaths.assert.allMatch { fileStorage.fileExists(it) } }

  private val Screenshot.filePaths
    get() = listOf(filename, middleSizedFilename!!, thumbnailFilename).map { screenshotService.getScreenshotPath(it) }

  private fun Screenshot.assertDeletedWithFiles() {
    executeInNewTransaction { screenshotService.find(id).assert.isNull() }
    filePaths.assert.noneMatch { fileStorage.fileExists(it) }
  }

  private fun Screenshot.assertKeptWithFiles() {
    executeInNewTransaction { screenshotService.find(id).assert.isNotNull }
    filePaths.assert.allMatch { fileStorage.fileExists(it) }
  }
}
