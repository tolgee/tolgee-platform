package io.tolgee.ee.service.notification

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.BranchMergeTestData
import io.tolgee.dtos.request.key.CreateKeyDto
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.repository.branching.BranchRepository
import io.tolgee.ee.service.branching.BranchSnapshotService
import io.tolgee.fixtures.andIsCreated
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.mapResponseTo
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.service.notification.work.NotificationPendingRepository
import io.tolgee.service.notification.work.NotificationRevisionExpander
import io.tolgee.service.notification.work.NotificationWorkBudget
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.repository.findByIdOrNull
import org.springframework.jdbc.core.JdbcTemplate

@Suppress("SpringJavaInjectionPointsAutowiringInspection")
class WorkNotificationBranchMergeTest : ProjectAuthControllerTest("/v2/projects/") {
  lateinit var testData: BranchMergeTestData

  @Autowired
  lateinit var branchRepository: BranchRepository

  @Autowired
  lateinit var branchSnapshotService: BranchSnapshotService

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var jdbcTemplate: JdbcTemplate

  @Autowired
  lateinit var expander: NotificationRevisionExpander

  @Autowired
  lateinit var notificationPendingRepository: NotificationPendingRepository

  @BeforeEach
  fun setup() {
    testData = BranchMergeTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.BRANCHING)
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    userAccount = null
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a merge into the default branch counts its new keys like an import`() {
    branchSnapshotService.createInitialSnapshot(testData.project.id, testData.mainBranch, testData.featureBranch)
    waitForNotThrowing(timeout = 10_000, pollTime = 250) {
      branchRepository
        .findByIdOrNull(testData.featureBranch.id)!!
        .pending.assert.isFalse
    }
    performProjectAuthPost("keys", CreateKeyDto(name = "merged.key", branch = "feature")).andIsCreated
    expandPending()
    newKeyItems().assert.isEmpty()

    val mergeId = createMergePreview()
    performProjectAuthPost("branches/merge/$mergeId/apply").andIsOk
    expandPending()

    val mergedKeyId =
      jdbcTemplate.queryForObject(
        "select k.id from key k join branch b on b.id = k.branch_id where k.name = 'merged.key' and b.is_default",
        Long::class.java,
      )!!
    newKeyItems().assert.containsExactly(mergedKeyId)
  }

  private fun createMergePreview(): Long {
    val response =
      performProjectAuthPost("branches/merge/preview", mapOf("sourceBranchId" to testData.featureBranch.id))
        .andIsOk
        .andReturn()
        .mapResponseTo<Map<String, Any>>()
    return (response["id"] as Number).toLong()
  }

  private fun expandPending() {
    executeInNewTransaction {
      notificationPendingRepository
        .findPendingRevisions(testData.project.id, 100)
        .forEach { expander.expandRevisionWithinBudget(it, NotificationWorkBudget(System.nanoTime(), 10_000)) }
    }
  }

  private fun newKeyItems(): List<Long> =
    jdbcTemplate
      .queryForList(
        "select item_id from notification_pending_item where project_id = ? and type = 'NEW_KEYS'",
        Long::class.java,
        testData.project.id,
      ).filterNotNull()
}
