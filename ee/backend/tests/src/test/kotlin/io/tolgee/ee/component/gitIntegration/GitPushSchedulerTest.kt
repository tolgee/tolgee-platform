package io.tolgee.ee.component.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.component.LockingProvider
import io.tolgee.component.SchedulingManager
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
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
@Import(InMemoryGitProvider.Configuration::class)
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

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val mappingId get() = testData.branchMapping.self.id
  private val now = Date()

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
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId, Date(now.time + 60_000))
    schedulingService.findDueIds().assert.isEmpty()
    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.isEmpty()

    makeDue(mappingId)
    scheduler.run()

    waitForNotThrowing(timeout = 10_000) { provider.pullRequests.assert.hasSize(1) }
    waitForNotThrowing(timeout = 10_000) { mapping(mappingId).nextPushAt.assert.isNull() }
  }

  @Test
  fun `a branch whose lock is taken is skipped`() {
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId)

    lockingProvider.withLocking(GitPushService.lockName(mappingId)) {
      thread { scheduler.pushDue(mappingId) }.join()
    }
    provider.pushedCommits.assert.isEmpty()

    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `many due branches are each pushed once`() {
    val added = mutableListOf<Long>()
    save {
      setSchedule(GitPushSchedule.QUIET)
      addConnections(5)
    }
    (1..5).forEach { provider.seedBranch("tolgee/repo-$it", "main", mapOf("README.md" to "readme")) }
    schedulingService
      .let { branchMappingRepository.findAllByProjectId(testData.project.id) }
      .forEach {
        added.add(it.id)
        makeDue(it.id)
      }

    scheduler.run()
    scheduler.run()

    waitForNotThrowing(timeout = 20_000) { schedulingService.findDueIds().assert.isEmpty() }
    waitForNotThrowing(timeout = 20_000) { provider.pullRequests.assert.hasSize(added.size) }
    provider.pushedCommits.assert.hasSize(added.size)
  }

  @Test
  fun `without the feature nothing is pushed and the branch is looked at again in an hour`() {
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId)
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
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId)
    configureGitHubApp(null)

    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.isEmpty()
    mapping(mappingId)
      .nextPushAt!!
      .time.assert
      .isEqualTo(now.time + Duration.ofHours(1).toMillis())
  }

  @Test
  fun `a push that never finished is due again`() {
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId)
    provider.failNextCall = IllegalStateException("the instance died")

    scheduler.pushDue(mappingId)

    schedulingService.findDueIds().assert.contains(mappingId)
    mapping(mappingId).lastError.assert.isNull()

    scheduler.pushDue(mappingId)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `a branch of a deleted project is not pushed`() {
    save { setSchedule(GitPushSchedule.QUIET) }
    makeDue(mappingId)
    executeInNewTransaction(platformTransactionManager) { projectService.deleteProject(testData.project.id) }

    schedulingService.findDueIds().assert.isEmpty()
    scheduler.pushDue(mappingId)

    provider.pushedCommits.assert.isEmpty()
  }

  private fun save(change: GitIntegrationTestData.() -> Unit) {
    testData = GitIntegrationTestData().apply(change)
    testDataService.saveTestData(testData.root)
  }

  private fun makeDue(
    id: Long,
    at: Date = Date(now.time - 1000),
  ) {
    executeInNewTransaction(platformTransactionManager) {
      val mapping = mapping(id)
      mapping.pendingSince = Date(now.time - 60_000)
      mapping.lastChangeAt = mapping.pendingSince
      mapping.nextPushAt = at
      branchMappingRepository.save(mapping)
    }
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
