package io.tolgee.service

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.ScreenshotDeletionTestData
import io.tolgee.fixtures.filePaths
import io.tolgee.model.Screenshot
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

  private lateinit var testData: ScreenshotDeletionTestData

  @BeforeEach
  fun setup() {
    testData = ScreenshotDeletionTestData()
    testDataService.saveTestData(testData.root)
    testData.featureScreenshot.assertKeptWithFiles()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `removing the last reference deletes all files`() {
    removeFromFeatureKey(testData.featureScreenshot)

    testData.featureScreenshot.assertDeletedWithFiles()
  }

  @Test
  fun `a screenshot used by another key keeps its files`() {
    removeFromFeatureKey(testData.screenshotSharedWithMain)

    testData.screenshotSharedWithMain.assertKeptWithFiles()
  }

  @Test
  fun `rolling back the removal keeps the files`() {
    assertThrows<IllegalStateException> {
      executeInNewTransaction(platformTransactionManager) {
        removeFromFeatureKey(testData.featureScreenshot)
        throw IllegalStateException("roll back")
      }
    }

    testData.featureScreenshot.assertKeptWithFiles()
  }

  @Test
  fun `hard deleting a key deletes the files`() {
    keyService.hardDeleteMultiple(listOf(testData.featureKey.id))

    testData.featureScreenshot.assertDeletedWithFiles()
  }

  @Test
  fun `hard deleting a project deletes the screenshots and their files`() {
    executeInNewTransaction(platformTransactionManager) { hardDeleteProject() }

    testData.featureScreenshot.assertDeletedWithFiles()
    testData.screenshotSharedWithMain.assertDeletedWithFiles()
  }

  @Test
  fun `rolling back a project deletion keeps the files`() {
    assertThrows<IllegalStateException> {
      executeInNewTransaction(platformTransactionManager) {
        hardDeleteProject()
        throw IllegalStateException("roll back")
      }
    }

    testData.featureScreenshot.assertKeptWithFiles()
  }

  private fun removeFromFeatureKey(screenshot: Screenshot) =
    screenshotService.removeScreenshotReferencesById(testData.featureKey, listOf(screenshot.id))

  private fun hardDeleteProject() =
    projectHardDeletingService.hardDeleteProject(projectService.get(testData.projectBuilder.self.id))

  private fun Screenshot.assertDeletedWithFiles() {
    screenshotService.find(id).assert.isNull()
    filePaths.assert.noneMatch { fileStorage.fileExists(it) }
  }

  private fun Screenshot.assertKeptWithFiles() {
    screenshotService.find(id).assert.isNotNull
    filePaths.assert.allMatch { fileStorage.fileExists(it) }
  }
}
