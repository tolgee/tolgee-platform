package io.tolgee.ee.component.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.activity.ActivityService
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.events.OnProjectActivityStoredEvent
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.activity.ActivityModifiedEntity
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.repository.activity.ActivityModifiedEntityRepository
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired
import java.util.Date
import kotlin.concurrent.thread

class GitChangeListenerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var activityService: ActivityService

  @Autowired
  lateinit var activityModifiedEntityRepository: ActivityModifiedEntityRepository

  lateinit var testData: GitIntegrationTestData

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a changed translation marks the connected branch`() {
    performProjectAuthPut("translations", mapOf("key" to "hello", "translations" to mapOf("en" to "Hello, changed")))
      .andIsOk

    waitForNotThrowing(timeout = 10_000) {
      branchMappingRepository
        .findById(testData.branchMapping.self.id)
        .get()
        .pendingSince.assert
        .isNotNull()
    }
  }

  @Test
  fun `a change is marked only after it is committed`() {
    // Saving the test data is a change too; let its marking arrive before the clock is set.
    waitForNotThrowing(timeout = 10_000) { lastChangeAt().assert.isNotNull() }
    val changedAt = Date(1_900_000_000_000L)
    setForcedDate(changedAt)
    val revision =
      ActivityRevision().apply {
        projectId = testData.projectBuilder.self.id
        modifiedEntities.add(ActivityModifiedEntity(this, "Translation", 1))
      }

    executeInNewTransaction(platformTransactionManager) {
      entityManager.persist(revision)
      entityManager.flush()
      applicationContext.publishEvent(OnProjectActivityStoredEvent(this, revision))
      Thread.sleep(1500)
      lastChangeAt()!!.time.assert.isNotEqualTo(changedAt.time)
    }

    waitForNotThrowing(timeout = 10_000) { lastChangeAt()!!.time.assert.isEqualTo(changedAt.time) }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a failure while marking does not reach the caller`() {
    val failing =
      mock<GitPushSchedulingService> { on { markChanged(any(), anyOrNull()) } doThrow IllegalStateException("boom") }
    val revision =
      ActivityRevision().apply {
        projectId = 1
        modifiedEntities.add(ActivityModifiedEntity(this, "Translation", 1))
      }

    GitChangeListener(failing, activityService, activityModifiedEntityRepository)
      .listen(OnProjectActivityStoredEvent(this, revision))

    verify(failing).markChanged(1, setOf(null))
  }

  private fun lastChangeAt(): Date? {
    var result: Date? = null
    thread {
      result =
        executeInNewTransaction(platformTransactionManager) {
          branchMappingRepository.findById(testData.branchMapping.self.id).get().lastChangeAt
        }
    }.join()
    return result
  }
}
