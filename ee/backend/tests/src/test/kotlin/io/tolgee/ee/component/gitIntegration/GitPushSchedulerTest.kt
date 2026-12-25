package io.tolgee.ee.component.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.GitRepositoryConnectionRequest
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.ee.service.gitIntegration.GitRepositoryConnectionService
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import java.util.Date
import kotlin.concurrent.thread

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitPushSchedulerTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var scheduler: GitPushScheduler

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  lateinit var provider: InMemoryGitProvider

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var lockingProvider: LockingProvider

  @Autowired
  lateinit var connectionService: GitRepositoryConnectionService

  @Autowired
  lateinit var gitPushService: GitPushService

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val mappingId get() = testData.branchMapping.self.id
  private val now = Date()
  private val due = Date(now.time - 1000)

  @BeforeEach
  fun setup() {
    // The checker of this or another cached context must not push behind the test's back.
    SchedulingManager.cancelAll()
    setForcedDate(now)
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    configureGitHubApp("set")
    provider.reset()
    provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    enabledFeaturesProvider.forceEnabled = null
    configureGitHubApp(null)
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a due branch is pushed and a branch that is not due is not`() {
    saveTestData { setDue(Date(now.time + 60_000)) }
    schedulingService.findDueIds(10).assert.isEmpty()
    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.isEmpty()

    currentDateProvider.move(Duration.ofMinutes(2))
    scheduler.run()

    waitForNotThrowing(timeout = 10_000) { provider.pullRequests.assert.hasSize(1) }
    waitForNotThrowing(timeout = 10_000) { mapping(mappingId).nextPushAt.assert.isNull() }
  }

  @Test
  fun `the first push comes by itself after connecting`() {
    saveTestData()
    provider.seedBranch("tolgee/web", "main", mapOf("README.md" to "readme"))
    val request =
      GitRepositoryConnectionRequest().apply {
        repositoryId = testData.otherAvailableRepository.self.repositoryId
        gitBranch = "main"
        path = "i18n/{languageTag}.json"
        commitMessage = "i18n: update translations"
      }
    val connected =
      executeInNewTransaction(platformTransactionManager) {
        connectionService
          .create(projectService.get(testData.project.id), request)
          .branches
          .single()
          .id
      }

    schedulingService.findDueIds(10).assert.containsExactly(connected)
    scheduler.pushDue(connected)

    provider.pullRequests
      .single()
      .repository.assert
      .isEqualTo("tolgee/web")
  }

  @Test
  fun `a branch whose lock is taken is skipped`() {
    saveTestData { setDue(due) }

    lockingProvider.withLocking(GitPushService.lockName(mappingId)) {
      thread { scheduler.pushDue(mappingId) }.join()
    }
    provider.pushedCommits.assert.isEmpty()

    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `many due branches are each pushed once`() {
    saveTestData {
      setDue(due)
      addConnections(5, dueAt = due)
    }
    (1..5).forEach { provider.seedBranch("tolgee/repo-$it", "main", mapOf("README.md" to "readme")) }

    scheduler.run()
    scheduler.run()

    waitForNotThrowing(timeout = 20_000) { schedulingService.findDueIds(10).assert.isEmpty() }
    waitForNotThrowing(timeout = 20_000) { provider.pullRequests.assert.hasSize(6) }
    provider.pushedCommits.assert.hasSize(6)
  }

  @Test
  fun `without the feature nothing is pushed and the branch is looked at again in an hour`() {
    saveTestData { setDue(due) }
    enabledFeaturesProvider.forceEnabled = emptySet()

    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.isEmpty()
    mapping(mappingId)
      .nextPushAt!!
      .time.assert
      .isEqualTo(now.time + Duration.ofHours(1).toMillis())
    mapping(mappingId).pendingSince.assert.isNotNull()
  }

  @Test
  fun `without GitHub settings nothing is pushed`() {
    saveTestData { setDue(due) }
    configureGitHubApp(null)

    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.isEmpty()
    mapping(mappingId)
      .nextPushAt!!
      .time.assert
      .isEqualTo(now.time + Duration.ofHours(1).toMillis())
  }

  @Test
  fun `a GitLab repository needs no GitHub settings`() {
    saveTestData {
      setGitLab()
      setDue(due)
    }
    configureGitHubApp(null)

    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.hasSize(1)
  }

  @Test
  fun `a push that never finished is due again`() {
    saveTestData { setDue(due) }
    provider.failNextCall = InstanceDied()

    assertThatThrownBy { scheduler.pushDue(mappingId) }.isInstanceOf(InstanceDied::class.java)

    schedulingService.findDueIds(10).assert.contains(mappingId)
    mapping(mappingId).lastError.assert.isNull()

    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `a branch of a deleted project is not pushed`() {
    saveTestData { setDue(due) }
    executeInNewTransaction(platformTransactionManager) { projectService.deleteProject(testData.project.id) }

    schedulingService.findDueIds(10).assert.isEmpty()
    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.isEmpty()
  }

  /** Not an Exception, so nothing catches it: the push ends without storing anything. */
  private class InstanceDied : Error("the instance died")

  @Test
  fun `a due check runs and plans the next one`() {
    saveTestData()
    val pushed = gitPushService.push(mappingId)
    provider.approve(pushed.pullRequestNumber!!)
    currentDateProvider.move(Duration.ofMinutes(6))

    scheduler.run()

    waitForNotThrowing(timeout = 10_000) {
      mapping(mappingId).pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    }
    mapping(mappingId)
      .nextCheckAt!!
      .time.assert
      .isEqualTo(now.time + Duration.ofMinutes(11).toMillis())
  }

  @Test
  fun `a check is skipped while the branch is being pushed`() {
    saveTestData()
    val pushed = gitPushService.push(mappingId)
    provider.approve(pushed.pullRequestNumber!!)
    currentDateProvider.move(Duration.ofMinutes(6))

    lockingProvider.withLocking(GitPushService.lockName(mappingId)) {
      thread { scheduler.checkDue(mappingId) }.join()
    }
    mapping(mappingId).pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)

    scheduler.checkDue(mappingId)
    mapping(mappingId).pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
  }

  @Test
  fun `without the feature nothing is checked and the branch is looked at again in an hour`() {
    saveTestData()
    val pushed = gitPushService.push(mappingId)
    provider.approve(pushed.pullRequestNumber!!)
    currentDateProvider.move(Duration.ofMinutes(6))
    enabledFeaturesProvider.forceEnabled = emptySet()

    scheduler.checkDue(mappingId)

    mapping(mappingId).pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping(mappingId)
      .nextCheckAt!!
      .time.assert
      .isEqualTo(now.time + Duration.ofMinutes(66).toMillis())
  }

  @Test
  fun `a check that is not due yet does not run`() {
    saveTestData()
    val pushed = gitPushService.push(mappingId)
    provider.approve(pushed.pullRequestNumber!!)

    scheduler.checkDue(mappingId)

    mapping(mappingId).pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
  }

  private fun saveTestData(prepare: GitIntegrationTestData.() -> Unit = {}) {
    testData = GitIntegrationTestData().apply(prepare)
    testDataService.saveTestData(testData.root)
  }

  private fun mapping(id: Long): GitBranchMapping = branchMappingRepository.findById(id).get()

  private fun configureGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }
}
