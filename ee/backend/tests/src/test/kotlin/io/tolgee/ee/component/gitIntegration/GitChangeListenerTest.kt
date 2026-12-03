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
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.springframework.beans.factory.annotation.Autowired

class GitChangeListenerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var activityService: ActivityService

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
  @ProjectJWTAuthTestMethod
  fun `a failure while marking does not reach the caller`() {
    val failing = mock<GitPushSchedulingService> { on { markChanged(any()) } doThrow IllegalStateException("boom") }
    val revision =
      ActivityRevision().apply {
        projectId = 1
        modifiedEntities.add(ActivityModifiedEntity(this, "Translation", 1))
      }

    GitChangeListener(failing, activityService).listen(OnProjectActivityStoredEvent(this, revision))

    verify(failing).markChanged(1)
  }
}
