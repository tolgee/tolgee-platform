package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitPushTiming
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitCommitPushTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var gitPushService: GitPushService

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var provider: InMemoryGitProvider

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val mappingId get() = testData.branchMapping.self.id
  private val head get() = GitPushService.pushBranchName(testData.project.id, "main")
  private val target get() = provider.tip(repository, "main")!!

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    testData.setSchedule(GitPushSchedule.QUIET)
    provider.reset()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a commit lands on the target branch, with no pull request`() {
    testData.setCommitMethod()
    save()

    val mapping = gitPushService.push(mappingId)

    target.files["i18n/en.json"].assert.contains("Hello")
    target.message.assert.isEqualTo("i18n: update translations")
    mapping.pushedCommitSha.assert.isEqualTo(target.sha)
    mapping.lastError.assert.isNull()
    mapping.pullRequestNumber.assert.isNull()
    provider.pullRequests.assert.isEmpty()
    provider.tip(repository, head).assert.isNull()
  }

  @Test
  fun `the first commit is pushed by the rhythm, with no person`() {
    testData.setCommitMethod()
    val seeded = save().sha

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isNotEqualTo(seeded)
    stored().lastPushedAt.assert.isNotNull()
  }

  @Test
  fun `nothing differs, so nothing is committed`() {
    testData.setCommitMethod()
    save()
    gitPushService.push(mappingId)
    val first = target.sha

    gitPushService.push(mappingId)

    target.sha.assert.isEqualTo(first)
  }

  @Test
  fun `a push in between is built on`() {
    testData.setCommitMethod()
    save()
    var pushedInBetween = false
    provider.beforeMove = {
      if (!pushedInBetween) provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code"))
      pushedInBetween = true
    }

    val mapping = gitPushService.push(mappingId)

    mapping.lastError.assert.isNull()
    target.files.keys.assert
      .contains("src/app.ts", "i18n/en.json", "i18n/cs.json")
  }

  @Test
  fun `a protected branch fails with its cause`() {
    testData.setCommitMethod()
    val seeded = save().sha
    provider.protect(repository, "main")

    val mapping = gitPushService.push(mappingId)

    mapping.lastError.assert.isEqualTo(Message.GIT_BRANCH_PROTECTED)
    target.sha.assert.isEqualTo(seeded)
  }

  @Test
  fun `a commit a person pushes while Tolgee's is refused does not count as Tolgee's`() {
    testData.setCommitMethod()
    save()
    provider.protect(repository, "main")
    provider.beforeMove = { provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code")) }

    val mapping = gitPushService.push(mappingId)

    mapping.lastError.assert.isEqualTo(Message.GIT_BRANCH_PROTECTED)
    mapping.pushedCommitSha.assert.isNull()
  }

  @Test
  fun `switching to commits closes the open pull request and plans the first commit after the quiet time`() {
    save()
    gitPushService.push(mappingId)
    provider.pullRequests
      .single()
      .open.assert
      .isTrue()

    val mapping = gitPushService.switchMethod(mappingId, GitPushMethod.COMMIT)

    provider.pullRequests
      .single()
      .open.assert
      .isFalse()
    provider.tip(repository, head).assert.isNull()
    mapping.pushMethod.assert.isEqualTo(GitPushMethod.COMMIT)
    mapping.pullRequestNumber.assert.isNull()
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt!!
      .time.assert
      .isEqualTo(mapping.pendingSince!!.time + GitPushTiming.QUIET_PERIOD.toMillis())
  }

  @Test
  fun `switching back to a pull request plans one when changes wait`() {
    testData.setCommitMethod()
    save()
    gitPushService.push(mappingId)

    val upToDate = gitPushService.switchMethod(mappingId, GitPushMethod.PULL_REQUEST)

    upToDate.pushMethod.assert.isEqualTo(GitPushMethod.PULL_REQUEST)
    upToDate.nextPushAt.assert.isNull()
    upToDate.pendingSince.assert.isNull()

    gitPushService.switchMethod(mappingId, GitPushMethod.COMMIT)
    gitPushService.push(mappingId)
    schedulingService.markChanged(testData.project.id)

    gitPushService
      .switchMethod(mappingId, GitPushMethod.PULL_REQUEST)
      .nextPushAt.assert
      .isNotNull()
  }

  @Test
  fun `a branch that was never pushed gets its first pull request at once when switched back`() {
    testData.setCommitMethod()
    save()

    gitPushService
      .switchMethod(mappingId, GitPushMethod.PULL_REQUEST)
      .nextPushAt.assert
      .isNotNull()
  }

  private fun save(): InMemoryGitProvider.Commit {
    testDataService.saveTestData(testData.root)
    return provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  private fun stored(): GitBranchMapping = branchMappingRepository.findById(mappingId).get()
}
