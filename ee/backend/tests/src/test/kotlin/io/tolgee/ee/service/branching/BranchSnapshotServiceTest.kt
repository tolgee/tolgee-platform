package io.tolgee.ee.service.branching

import io.tolgee.AbstractSpringTest
import io.tolgee.development.testDataBuilder.data.BranchSnapshotTestData
import io.tolgee.ee.repository.branching.KeySnapshotRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional

@SpringBootTest
class BranchSnapshotServiceTest : AbstractSpringTest() {
  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var keySnapshotRepository: KeySnapshotRepository

  private lateinit var testData: BranchSnapshotTestData

  @BeforeEach
  fun setup() {
    testData = BranchSnapshotTestData()
    testDataService.saveTestData(testData.root)
    branchSnapshotService.createInitialSnapshot(
      testData.project.id,
      testData.mainBranch,
      testData.featureBranch,
    )
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @Transactional
  fun `snapshot stores key meta tags`() {
    val snapshotTags = getSnapshotKey().keyMetaSnapshot!!.tags
    snapshotTags.assert.hasSize(3)
    snapshotTags.assert.containsExactlyInAnyOrder("abc", "def", "ghi")
  }

  @Test
  @Transactional
  fun `snapshot stores translation labels`() {
    val snapshotTranslation =
      getSnapshotKey()
        .translations
        .first { it.language == "en" }

    snapshotTranslation.labels.assert.containsExactlyInAnyOrder("prod")
  }

  @Test
  @Transactional
  fun `snapshot stores key screenshot references`() {
    val snapshot = getSnapshotKey()

    snapshot.screenshotReferences.assert.hasSize(1)
  }

  @Test
  @Transactional
  fun `snapshot stores translations`() {
    val snapshotTranslation =
      getSnapshotKey()
        .translations
        .first { it.language == "en" }

    snapshotTranslation.value.assert.isEqualTo("Snapshot text")
    snapshotTranslation.state.assert.isEqualTo(testData.translationEn.state)
  }

  private fun getSnapshotKey() =
    keySnapshotRepository
      .findAllByBranchId(testData.featureBranch.id)
      .first { it.name == testData.keyToSnapshot.name }
}
