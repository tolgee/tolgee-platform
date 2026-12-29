package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPullRequestState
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

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitEditsInGitTest : AbstractSpringTest() {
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

  @Autowired
  lateinit var pullRequestTracker: GitPullRequestTracker

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val english = "i18n/en.json"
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
  fun `a commit that is due does not replace a value that was changed in Git`() {
    saveWithFirstCommit()
    val edited = editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isEqualTo(edited.sha)
    val stored = stored()
    stored.changedInGit.assert.isTrue()
    stored.nextPushAt.assert.isNull()
    stored.pendingSince.assert.isNotNull()
    stored.lastError.assert.isNull()
  }

  @Test
  fun `a push by hand does not replace it either`() {
    saveWithFirstCommit()
    val edited = editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()

    val mapping = gitPushService.push(mappingId)

    target.sha.assert.isEqualTo(edited.sha)
    mapping.changedInGit.assert.isTrue()
  }

  @Test
  fun `a key that was deleted in Git stops the commit`() {
    saveWithFirstCommit()
    val edited = editInGit { "{\"cart\": {\"items\": \"Items\"}}" }
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isEqualTo(edited.sha)
    stored().changedInGit.assert.isTrue()
  }

  @Test
  fun `a key edited in Git that becomes a plural in Tolgee stops the commit`() {
    testData.setAppleStrings()
    saveWithFirstCommit()
    val strings = "ios/en.lproj/Localizable.strings"
    val edited =
      provider.seedBranch(
        repository,
        "main",
        mapOf(strings to target.files.getValue(strings).replace("\"Items\"", "\"Items from Git\"")),
      )
    makePluralInTolgee("cart.items")

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isEqualTo(edited.sha)
    stored().changedInGit.assert.isTrue()
  }

  @Test
  fun `a key that was only added in Git does not stop the commit`() {
    saveWithFirstCommit()
    val edited = editInGit { it.replaceFirst("{", "{\n  \"only_in_git\": \"Mine\",") }
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isNotEqualTo(edited.sha)
    target.files
      .getValue(english)
      .assert
      .contains("Changed in Tolgee")
      .contains("only_in_git")
    stored().changedInGit.assert.isFalse()
  }

  @Test
  fun `a commit somewhere else in the repository does not stop the commit`() {
    saveWithFirstCommit()
    val other = provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code"))
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isNotEqualTo(other.sha)
    stored().changedInGit.assert.isFalse()
  }

  @Test
  fun `resuming replaces what was changed in Git and ends the pause`() {
    saveWithFirstCommit()
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()
    gitPushService.pushLocked(mappingId)

    val mapping = gitPushService.push(mappingId, GitPushConfirmation.REPLACE_COMMITS)

    target.files
      .getValue(english)
      .assert
      .contains("Changed in Tolgee")
      .doesNotContain("Hi from Git")
    mapping.changedInGit.assert.isFalse()
    mapping.syncedCommitSha.assert.isEqualTo(target.sha)
  }

  @Test
  fun `a paused branch stays paused when the next push is due`() {
    saveWithFirstCommit()
    val edited = editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()
    gitPushService.pushLocked(mappingId)
    changeInTolgee("Changed again")

    gitPushService.pushLocked(mappingId)

    target.sha.assert.isEqualTo(edited.sha)
    stored().changedInGit.assert.isTrue()
    stored().nextPushAt.assert.isNull()
  }

  @Test
  fun `after a merged pull request a value changed in Git stops the next one`() {
    save()
    val first = gitPushService.push(mappingId)
    provider.merge(repository, first.pullRequestNumber!!)
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    provider.pullRequests
      .count { !it.merged }
      .assert
      .isEqualTo(0)
    val stored = stored()
    stored.changedInGit.assert.isTrue()
    stored.pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
  }

  @Test
  fun `after a merged pull request the next one opens when Git was left alone`() {
    save()
    val first = gitPushService.push(mappingId)
    provider.merge(repository, first.pullRequestNumber!!)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    stored().pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    stored().changedInGit.assert.isFalse()
  }

  @Test
  fun `after resuming, the next push of the open pull request is not paused again`() {
    save()
    val first = gitPushService.push(mappingId)
    provider.merge(repository, first.pullRequestNumber!!)
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()
    gitPushService.pushLocked(mappingId)
    gitPushService.push(mappingId, GitPushConfirmation.REPLACE_COMMITS)
    changeInTolgee("Changed again")

    gitPushService.pushLocked(mappingId)

    stored().changedInGit.assert.isFalse()
    provider
      .tip(repository, head)!!
      .files
      .getValue(english)
      .assert
      .contains("Changed again")
  }

  @Test
  fun `an edit that came in with Update branch is not taken for what Tolgee pushed`() {
    save()
    val first = gitPushService.push(mappingId)
    val own = first.pushedCommitSha
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!)
    pullRequestTracker.checkLocked(mappingId)
    provider.merge(repository, first.pullRequestNumber!!)
    pullRequestTracker.checkLocked(mappingId)

    stored().syncedCommitSha.assert.isEqualTo(own)
  }

  @Test
  fun `a merge into the pull request that edits a text Tolgee pushes stops the next push`() {
    save()
    val first = gitPushService.push(mappingId)
    val pushed = provider.tip(repository, head)!!.files.getValue(english)
    val merged =
      provider.updateBranch(
        repository,
        first.pullRequestNumber!!,
        mapOf(english to pushed.replace("\"Hello\"", "\"Hi from the merge\"")),
      )
    pullRequestTracker.checkLocked(mappingId)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    provider
      .tip(repository, head)!!
      .sha.assert
      .isEqualTo(merged.sha)
    stored().changedInGit.assert.isTrue()
  }

  @Test
  fun `a check pauses an up-to-date branch whose value was changed in Git`() {
    saveWithFirstCommit()
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }

    check()

    val stored = stored()
    stored.changedInGit.assert.isTrue()
    stored.nextPushAt.assert.isNull()
  }

  @Test
  fun `a check remembers a tip with nothing to push`() {
    saveWithFirstCommit()
    val edited = editInGit { it.replaceFirst("{", "{\n  \"only_in_git\": \"Mine\",") }

    check()

    val stored = stored()
    stored.changedInGit.assert.isFalse()
    stored.syncedCommitSha.assert.isEqualTo(edited.sha)
  }

  @Test
  fun `a check ends the pause when the edit was taken back`() {
    saveWithFirstCommit()
    val pushed = target.files.getValue(english)
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    check()
    editInGit { pushed }

    check()

    stored().changedInGit.assert.isFalse()
  }

  @Test
  fun `a check ends a pause that a push began, once the edit was taken back`() {
    saveWithFirstCommit()
    val pushed = target.files.getValue(english)
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    changeInTolgee()
    gitPushService.pushLocked(mappingId)
    editInGit { pushed }

    check()

    val stored = stored()
    stored.changedInGit.assert.isFalse()
    stored.nextPushAt.assert.isNotNull()
  }

  @Test
  fun `a check moves on past a commit that touched no translation file`() {
    saveWithFirstCommit()
    val other = provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code"))

    check()

    val stored = stored()
    stored.changedInGit.assert.isFalse()
    stored.syncedCommitSha.assert.isEqualTo(other.sha)
  }

  @Test
  fun `a refresh plans a push for a change in Tolgee that nothing noticed`() {
    saveWithFirstCommit()
    changeInTolgee(noticed = false)

    check()

    stored().pendingSince.assert.isNull()

    refresh()

    val stored = stored()
    stored.changedInGit.assert.isFalse()
    stored.pendingSince.assert.isNotNull()
  }

  @Test
  fun `a branch with nothing to compare with is paused when the repository differs`() {
    testData.setCommitMethod()
    testData.setPushedBefore()
    save()
    provider.seedBranch(repository, "main", mapOf(english to "{\"hello\": \"Hi from Git\"}"))

    check()

    stored().changedInGit.assert.isTrue()
  }

  @Test
  fun `a branch with nothing to compare with stays paused when a change waits in Tolgee`() {
    testData.setCommitMethod()
    testData.setPushedBefore()
    save()
    provider.seedBranch(repository, "main", mapOf(english to "{\"hello\": \"Hi from Git\"}"))
    check()
    changeInTolgee()

    refresh()

    stored().changedInGit.assert.isTrue()
  }

  @Test
  fun `a check ends the pause when the same change was made in Tolgee`() {
    saveWithFirstCommit()
    editInGit { it.replace("\"Hello\"", "\"Hi from Git\"") }
    check()
    changeInTolgee(key = "hello", text = "Hi from Git")

    check()

    stored().changedInGit.assert.isFalse()
  }

  @Test
  fun `a failure that a check stored goes away with its cause, also on a manual schedule`() {
    testData.setSchedule(GitPushSchedule.MANUAL)
    saveWithFirstCommit()
    provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code"))
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found")
    check()

    check()

    stored().lastError.assert.isNull()
  }

  @Test
  fun `a check shows that the repository cannot be read any more`() {
    saveWithFirstCommit()
    provider.seedBranch(repository, "main", mapOf("src/app.ts" to "code"))
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found")

    check()

    stored().lastError.assert.isEqualTo(Message.GIT_PROVIDER_ACCESS_LOST)
  }

  @Test
  fun `a check leaves a branch alone whose changes wait`() {
    saveWithFirstCommit()
    changeInTolgee()

    check()

    stored().changedInGit.assert.isFalse()
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  private fun saveWithFirstCommit() {
    testData.setCommitMethod()
    save()
    gitPushService.push(mappingId)
  }

  private fun editInGit(edit: (String) -> String): InMemoryGitProvider.Commit {
    return provider.seedBranch(repository, "main", mapOf(english to edit(target.files.getValue(english))))
  }

  /** The listener that marks the branch in the application is replaced by a mock here. */
  private fun changeInTolgee(
    text: String = "Changed in Tolgee",
    noticed: Boolean = true,
    key: String = "cart.items",
  ) {
    executeInNewTransaction(platformTransactionManager) {
      val key = keyService.find(testData.project.id, key, null)!!
      translationService.setForKey(key, mapOf("en" to text))
      if (noticed) schedulingService.markChanged(testData.project.id)
    }
  }

  private fun makePluralInTolgee(name: String) {
    executeInNewTransaction(platformTransactionManager) {
      val key = keyService.find(testData.project.id, name, null)!!
      key.isPlural = true
      translationService.setForKey(key, mapOf("en" to "{count, plural, one {# item} other {# items}}"))
      schedulingService.markChanged(testData.project.id)
    }
  }

  private fun check() = gitPushService.checkBranches(testData.project.id)

  private fun refresh() = gitPushService.checkBranches(testData.project.id, thorough = true)

  private fun stored(): GitBranchMapping = branchMappingRepository.findById(mappingId).get()
}
