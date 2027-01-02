package io.tolgee.ee.service.branching

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.ScreenshotDeletionTestData
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.fixtures.filePaths
import io.tolgee.model.Screenshot
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class BranchScreenshotDeletionTest : AbstractSpringTest() {
  @Autowired
  private lateinit var branchCleanupService: BranchCleanupService

  @Autowired
  private lateinit var branchService: BranchServiceImpl

  @Autowired
  private lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  private lateinit var branchRepository: BranchRepository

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
  fun `cleaning up a branch deletes only screenshots used nowhere else`() {
    branchCleanupService.cleanupBranch(testData.projectBuilder.self.id, testData.featureBranch.id)

    branchRepository
      .findById(testData.featureBranch.id)
      .isPresent.assert
      .isFalse()
    testData.featureScreenshot.assertDeletedWithFiles()
    testData.screenshotSharedWithMain.assertKeptWithFiles()
    testData.screenshotSharedWithKeyWithoutBranch.assertKeptWithFiles()
  }

  @Test
  fun `merging removed screenshots deletes only those used nowhere else`() {
    createSnapshot()
    screenshotService.removeScreenshotReferencesById(
      testData.featureKey,
      listOf(testData.screenshotSharedWithMain.id, testData.screenshotSharedWithBoth.id),
    )
    testData.screenshotSharedWithMain.assertKeptWithFiles()

    mergeFeatureBranch()

    testData.screenshotSharedWithMain.assertDeletedWithFiles()
    testData.featureScreenshot.assertKeptWithFiles()
    testData.screenshotSharedWithBoth.assertKeptWithFiles()
    screenshotService
      .findAll(testData.keyWithoutBranch)
      .map { it.id }
      .assert
      .contains(testData.screenshotSharedWithBoth.id)
    screenshotService
      .findAll(testData.mainKey)
      .map { it.id }
      .assert
      .doesNotContain(testData.screenshotSharedWithBoth.id)
  }

  @Test
  fun `merging a deleted key deletes its screenshots with their files`() {
    createSnapshot()
    keyService.hardDeleteMultiple(listOf(testData.featureKeyToDelete.id))
    testData.screenshotOfKeyToDelete.assertKeptWithFiles()

    mergeFeatureBranch()

    keyService
      .find(testData.mainKeyToDelete.id)
      .assert
      .isNull()
    testData.screenshotOfKeyToDelete.assertDeletedWithFiles()
  }

  private fun createSnapshot() {
    branchSnapshotService.createInitialSnapshot(
      testData.projectBuilder.self.id,
      testData.mainBranch,
      testData.featureBranch,
    )
  }

  private fun mergeFeatureBranch() {
    val merge =
      branchService.dryRunMerge(
        branchRepository.findById(testData.featureBranch.id).get(),
        branchRepository.findById(testData.mainBranch.id).get(),
      )
    branchService.applyMerge(testData.projectBuilder.self.id, merge.id)
  }

  private fun Screenshot.assertDeletedWithFiles() {
    screenshotService.find(id).assert.isNull()
    filePaths.assert.noneMatch { fileStorage.fileExists(it) }
  }

  private fun Screenshot.assertKeptWithFiles() {
    screenshotService.find(id).assert.isNotNull
    filePaths.assert.allMatch { fileStorage.fileExists(it) }
  }
}
