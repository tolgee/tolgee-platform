package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import java.util.Date
import kotlin.concurrent.thread

@SpringBootTest
class GitPushSchedulingServiceTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var connectionRepository: GitRepositoryConnectionRepository

  lateinit var testData: GitIntegrationTestData

  private val appRepositoryId get() = testData.availableRepository.self.repositoryId

  private val t0 = Date(1_800_000_000_000L)

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a change schedules the push`() {
    saveTestData(GitPushSchedule.QUIET)

    schedulingService.markChanged(testData.project.id)

    val mapping = mapping()
    mapping.pendingSince!!
      .time.assert
      .isEqualTo(t0.time)
    mapping.lastChangeAt!!
      .time.assert
      .isEqualTo(t0.time)
    mapping.nextPushAt!!
      .time.assert
      .isEqualTo(after(15))
  }

  @Test
  fun `a second change keeps the first time and moves the push`() {
    saveTestData(GitPushSchedule.QUIET)
    schedulingService.markChanged(testData.project.id)
    currentDateProvider.move(Duration.ofMinutes(10))

    schedulingService.markChanged(testData.project.id)

    val mapping = mapping()
    mapping.pendingSince!!
      .time.assert
      .isEqualTo(t0.time)
    mapping.lastChangeAt!!
      .time.assert
      .isEqualTo(after(10))
    mapping.nextPushAt!!
      .time.assert
      .isEqualTo(after(25))
  }

  @Test
  fun `a manual branch only remembers that something waits`() {
    saveTestData(GitPushSchedule.MANUAL)

    schedulingService.markChanged(testData.project.id)

    mapping()
      .pendingSince!!
      .time.assert
      .isEqualTo(t0.time)
    mapping().nextPushAt.assert.isNull()
  }

  @Test
  fun `a failing branch is not brought forward by a change`() {
    saveTestData(GitPushSchedule.QUIET) {
      setFailing(attempts = 3, failedAt = t0)
      setPending(since = Date(t0.time - Duration.ofHours(2).toMillis()))
    }
    currentDateProvider.move(Duration.ofMinutes(1))

    schedulingService.markChanged(testData.project.id)

    mapping()
      .nextPushAt!!
      .time.assert
      .isEqualTo(after(60))
  }

  @Test
  fun `a project without a connection is left alone`() {
    saveTestData(GitPushSchedule.QUIET)

    schedulingService.markChanged(testData.project.id + 1_000_000)

    mapping().pendingSince.assert.isNull()
    mapping().nextPushAt.assert.isNull()
  }

  @Test
  fun `postpone moves only the next push`() {
    saveTestData(GitPushSchedule.QUIET)
    schedulingService.markChanged(testData.project.id)

    schedulingService.postpone(testData.branchMapping.self.id)

    mapping()
      .nextPushAt!!
      .time.assert
      .isEqualTo(after(60))
    mapping()
      .pendingSince!!
      .time.assert
      .isEqualTo(t0.time)
  }

  @Test
  fun `a return from GitHub takes the new installation and name and retries a failing branch`() {
    saveTestData(GitPushSchedule.QUIET) {
      setFailing()
      addConnectionOfOtherOrganization()
    }

    schedulingService.onRepositoriesRefreshed(
      organizationId,
      listOf(GitHubRepository(appRepositoryId, "tolgee/app-renamed", 99, "main")),
    )

    executeInNewTransaction(platformTransactionManager) {
      val connection = connectionRepository.findById(testData.connection.self.id).get()
      connection.installationId.assert.isEqualTo(99)
      connection.repositoryFullName.assert.isEqualTo("tolgee/app-renamed")
      mapping()
        .nextPushAt!!
        .time.assert
        .isEqualTo(t0.time)
      val other = connectionRepository.findById(testData.connectionOfOtherOrganization.self.id).get()
      other.installationId.assert.isEqualTo(55)
      other.repositoryFullName.assert.isEqualTo("tolgee/app")
    }
  }

  @Test
  fun `a return from GitHub ends the lost access of a manual branch and does not schedule it`() {
    saveTestData(GitPushSchedule.MANUAL) { setFailing() }

    returnFromGitHub()

    mapping().lastError.assert.isNull()
    mapping().nextPushAt.assert.isNull()
  }

  @Test
  fun `a return from GitHub keeps another failure of a manual branch`() {
    saveTestData(GitPushSchedule.MANUAL) { setFailing(error = Message.GIT_BRANCH_PROTECTED) }

    returnFromGitHub()

    mapping().lastError.assert.isEqualTo(Message.GIT_BRANCH_PROTECTED)
  }

  @Test
  fun `a return from GitHub keeps what a push stored meanwhile`() {
    saveTestData(GitPushSchedule.QUIET) { setFailing() }
    val pushedAt = Date(t0.time - 1000)

    executeInNewTransaction(platformTransactionManager) {
      mapping()
      thread { storePush(pushedAt) }.join()
      schedulingService.onRepositoriesRefreshed(
        organizationId,
        listOf(GitHubRepository(appRepositoryId, "tolgee/app", 77, "main")),
      )
    }

    mapping()
      .lastPushedAt!!
      .time.assert
      .isEqualTo(pushedAt.time)
    mapping().lastError.assert.isNull()
    mapping().nextPushAt.assert.isNull()
  }

  @Test
  fun `finds what is due`() {
    saveTestData(GitPushSchedule.QUIET)
    schedulingService.markChanged(testData.project.id)
    schedulingService.findDueIds(10).assert.isEmpty()

    currentDateProvider.move(Duration.ofMinutes(15))

    schedulingService.findDueIds(10).assert.containsExactly(testData.branchMapping.self.id)
  }

  @Test
  fun `takes no more due branches than asked for`() {
    saveTestData(GitPushSchedule.QUIET) { addConnections(3, dueAt = t0) }

    schedulingService.findDueIds(2).assert.hasSize(2)
    schedulingService.findDueIds(0).assert.isEmpty()
  }

  private fun returnFromGitHub() {
    schedulingService.onRepositoriesRefreshed(
      organizationId,
      listOf(GitHubRepository(appRepositoryId, "tolgee/app", 99, "main")),
    )
  }

  private fun saveTestData(
    schedule: GitPushSchedule,
    prepare: GitIntegrationTestData.() -> Unit = {},
  ) {
    testData =
      GitIntegrationTestData().apply {
        setSchedule(schedule)
        prepare()
      }
    testDataService.saveTestData(testData.root)
    setForcedDate(t0)
  }

  private val organizationId get() = testData.organizationBuilder.self.id

  private fun after(minutes: Long) = t0.time + Duration.ofMinutes(minutes).toMillis()

  private fun mapping(): GitBranchMapping = branchMappingRepository.findById(testData.branchMapping.self.id).get()

  /** What a push that succeeds on another thread writes to the branch. */
  private fun storePush(pushedAt: Date) {
    executeInNewTransaction(platformTransactionManager) {
      val mapping = mapping()
      mapping.lastError = null
      mapping.lastPushedAt = pushedAt
      branchMappingRepository.save(mapping)
    }
  }
}
