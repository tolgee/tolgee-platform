package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.activity.ActivityService
import io.tolgee.activity.data.ActivityType
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.GitPushConfirmation
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.model.activity.ActivityRevision
import io.tolgee.model.enums.SystemActor
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitMergeBlocker
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPullRequestState
import io.tolgee.model.gitIntegration.GitPushMethod
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.assert
import io.tolgee.util.I18n
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.domain.PageRequest
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Duration
import java.util.Date

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitPullRequestBehaviourTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var gitPushService: GitPushService

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  lateinit var pullRequestTracker: GitPullRequestTracker

  @Autowired
  lateinit var activityService: ActivityService

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var provider: InMemoryGitProvider

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val headBranch get() = GitPushService.pushBranchName(testData.project.id, "main")
  private val now = Date()

  @BeforeEach
  fun setup() {
    setForcedDate(now)
    provider.reset()
    provider.now = { currentDateProvider.date }
    provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a push remembers its commit and plans the first check`() {
    saveTestData()

    val mapping = push()

    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping.pushedCommitSha.assert.isEqualTo(headTip())
    mapping.checkedTargetSha.assert.isEqualTo(provider.tip(repository, "main")!!.sha)
    mapping.nextCheckAt!!
      .time.assert
      .isEqualTo(now.time + 5 * 60_000)
  }

  @Test
  fun `an approved pull request is left alone by a push`() {
    saveTestData()
    val first = push()
    val tip = headTip()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")

    val second = push()

    headTip().assert.isEqualTo(tip)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    second.pendingSince.assert.isNotNull()
    second.nextPushAt.assert.isNull()
    second.lastError.assert.isNull()
  }

  @Test
  fun `a confirmed push updates an approved pull request`() {
    saveTestData()
    val first = push()
    val tip = headTip()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")

    val second = push(GitPushConfirmation.APPROVED)

    headTip().assert.isNotEqualTo(tip)
    pushed("i18n/en.json").assert.contains("Hello again")
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pendingSince.assert.isNull()
  }

  @Test
  fun `resume also updates an approved pull request`() {
    saveTestData()
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")

    push(GitPushConfirmation.REPLACE_COMMITS)

    pushed("i18n/en.json").assert.contains("Hello again")
  }

  @Test
  fun `a commit by a person pauses the updates`() {
    saveTestData()
    push()
    val theirs = provider.commitByPerson(repository, headBranch, mapOf("i18n/en.json" to "{\"hello\":\"By hand\"}"))
    changeEnglish("Hello again")

    val second = push()

    headTip().assert.isEqualTo(theirs.sha)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    second.pendingSince.assert.isNotNull()
    second.nextPushAt.assert.isNull()
  }

  @Test
  fun `confirming the approved update does not replace a person's commit`() {
    saveTestData()
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    val theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))
    changeEnglish("Hello again")

    val second = push(GitPushConfirmation.APPROVED)

    headTip().assert.isEqualTo(theirs.sha)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
  }

  @Test
  fun `resume replaces a person's commit even when no file differs`() {
    saveTestData()
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    val theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))

    val second = push(GitPushConfirmation.REPLACE_COMMITS)

    headTip().assert.isNotEqualTo(theirs.sha)
    provider
      .tip(repository, headBranch)!!
      .files.assert
      .doesNotContainKey("notes.txt")
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pushedCommitSha.assert.isEqualTo(headTip())
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
  }

  @Test
  fun `updating the branch from its target does not pause`() {
    saveTestData()
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    val merge = provider.updateBranch(repository, first.pullRequestNumber!!)

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pushedCommitSha.assert.isEqualTo(merge.sha)
    headTip().assert.isEqualTo(merge.sha)

    changeEnglish("Hello again")
    val third = push()

    third.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    pushed("i18n/en.json").assert.contains("Hello again")
  }

  @Test
  fun `a push after its own failure is not read as a person's commit`() {
    saveTestData()
    provider.failOpenPullRequest = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    val failed = push()
    failed.lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    failed.pushedCommitSha.assert.isEqualTo(headTip())

    val first = push()
    first.lastError.assert.isNull()
    first.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)

    changeEnglish("Hello again")
    provider.failUpdatePullRequestBody = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    push().lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    changeEnglish("Hello once more")

    val last = push()

    last.lastError.assert.isNull()
    last.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    pushed("i18n/en.json").assert.contains("Hello once more")
  }

  @Test
  fun `a person's commit on the branch of a pull request that failed to open is not replaced`() {
    saveTestData()
    provider.failOpenPullRequest = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    push()
    val theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "by a person"))

    val retried = push()

    headTip().assert.isEqualTo(theirs.sha)
    retried.changedInGit.assert.isTrue()

    push(GitPushConfirmation.REPLACE_COMMITS)

    provider
      .tip(repository, headBranch)!!
      .files.assert
      .doesNotContainKey("notes.txt")
  }

  @Test
  fun `a moved target with the same files leaves the pull request alone`() {
    saveTestData()
    push()
    val tip = headTip()
    val target = provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))

    val second = push()

    headTip().assert.isEqualTo(tip)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.checkedTargetSha.assert.isEqualTo(target.sha)
  }

  @Test
  fun `a moved target whose translation files changed rebuilds even when the files come out the same`() {
    saveTestData()
    push()
    val tip = headTip()
    val english = pushed("i18n/en.json")
    val target = provider.seedBranch(repository, "main", mapOf("i18n/en.json" to english))

    val second = push()

    headTip().assert.isNotEqualTo(tip)
    provider
      .tip(repository, headBranch)!!
      .parent.assert
      .isEqualTo(target.sha)
    second.checkedTargetSha.assert.isEqualTo(target.sha)
  }

  @Test
  fun `a pull request closed by a person comes back with a push by hand`() {
    saveTestData()
    val first = push()
    provider.close(first.pullRequestNumber!!)

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pullRequestNumber.assert.isNotEqualTo(first.pullRequestNumber)
    provider.pullRequests
      .count { it.open }
      .assert
      .isEqualTo(1)
  }

  @Test
  fun `an automatic push planned before the close does not reopen the pull request`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    changeEnglish("Hello again")
    currentDateProvider.move(Duration.ofMinutes(1))
    provider.close(first.pullRequestNumber!!)

    gitPushService.pushLocked(testData.branchMapping.self.id)

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.CLOSED)
    mapping.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    mapping.pendingSince.assert.isNull()
    mapping.nextPushAt.assert.isNull()
    mapping.nextCheckAt.assert.isNull()
    provider.pullRequests
      .count { it.open }
      .assert
      .isEqualTo(0)
  }

  @Test
  fun `an automatic push for a change after the close opens a new pull request`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.close(first.pullRequestNumber!!)
    currentDateProvider.move(Duration.ofMinutes(1))
    changeEnglish("Hello again")

    gitPushService.pushLocked(testData.branchMapping.self.id)

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping.pullRequestNumber.assert.isNotEqualTo(first.pullRequestNumber)
  }

  @Test
  fun `a reopened pull request is found again by the next push`() {
    saveTestData()
    val first = push()
    provider.close(first.pullRequestNumber!!)
    provider.reopen(first.pullRequestNumber!!)
    changeEnglish("Hello again")

    val second = push()

    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `closing its own pull request leaves the branch up to date`() {
    saveTestData()
    val first = push()
    val files = provider.tip(repository, headBranch)!!.files
    provider.seedBranch(repository, "main", files)

    val second = push()

    provider.pullRequests
      .single { it.number == first.pullRequestNumber }
      .open.assert
      .isFalse()
    second.pullRequestState.assert.isNull()
    second.pullRequestNumber.assert.isNull()
    second.nextCheckAt.assert.isNull()
  }

  @Test
  fun `a branch without an open pull request is not checked`() {
    saveTestData { setCheckDue() }

    check()

    mapping().nextCheckAt.assert.isNull()
  }

  @Test
  fun `a check notices an approval`() {
    saveTestData()
    val first = push()
    val tip = headTip()
    provider.approve(first.pullRequestNumber!!)

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    headTip().assert.isEqualTo(tip)
  }

  @Test
  fun `a check of a project asks about its open pull requests before they are due`() {
    saveTestData()
    val first = push()
    provider.approve(first.pullRequestNumber!!)

    gitPushService.checkBranches(testData.project.id)

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
  }

  @Test
  fun `a check notices a person's commit`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
  }

  @Test
  fun `a pull request that becomes paused gets one comment that says how to resume`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))

    check()
    check()
    changeEnglish("Hello again")
    push()

    val comment =
      provider.pullRequests
        .single()
        .comments
        .single()
    comment.assert.startsWith("Pushes to this pull request are paused")
    comment.assert.contains("Resume pushes")
    comment.assert.contains("https://dummy-url.com/projects/${testData.project.id}/developer/git")
  }

  @Test
  fun `every provider has its text of the pause comment`() {
    GitProvider.entries.forEach { provider ->
      val key = "git-integration.pause-comment.$provider"
      I18n()
        .translate(key, "the Git tab")
        .assert
        .isNotEqualTo(key)
        .contains("the Git tab")
      val resumeKey = "git-integration.resume-comment.$provider"
      I18n().translate(resumeKey).assert.isNotEqualTo(resumeKey)
    }
  }

  @Test
  fun `a push that finds a person's commit comments on the pull request`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("i18n/en.json" to "{\"hello\":\"By hand\"}"))
    changeEnglish("Hello again")

    push()
    push()

    provider.pullRequests
      .single()
      .comments.assert
      .hasSize(1)
  }

  @Test
  fun `the comment follows every pause and resume`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))
    check()

    push(GitPushConfirmation.REPLACE_COMMITS)

    comments()
      .single()
      .assert
      .isEqualTo("Pushes to this pull request are no longer paused.")

    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine again"))
    check()

    comments()
      .single()
      .assert
      .startsWith("Pushes to this pull request are paused")
  }

  @Test
  fun `a deleted comment is written again at the next pause and not at a resume`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))
    check()
    provider.pullRequests
      .single()
      .comments
      .clear()

    push(GitPushConfirmation.REPLACE_COMMITS)
    comments().assert.isEmpty()

    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine again"))
    check()
    comments().assert.hasSize(1)
  }

  @Test
  fun `a new pull request gets a comment of its own`() {
    saveTestData()
    val first = push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))
    check()
    provider.merge(repository, first.pullRequestNumber!!)
    check()
    changeEnglish("Hello again")
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine again"))

    check()

    provider.pullRequests.assert.hasSize(2)
    provider.pullRequests.forEach {
      it.comments
        .single()
        .assert
        .startsWith("Pushes to this pull request are paused")
    }
  }

  @Test
  fun `a comment that fails does not keep the pull request from being paused`() {
    saveTestData()
    push()
    provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))
    provider.failComment = IllegalStateException("not an answer of the provider")

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    provider.pullRequests
      .single()
      .comments.assert
      .isEmpty()
  }

  @Test
  fun `a check notices that the approval is gone and plans the waiting changes`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")
    gitPushService.pushLocked(testData.branchMapping.self.id)
    mapping().nextPushAt.assert.isNull()
    provider.dismissApproval(first.pullRequestNumber!!)

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt.assert.isNotNull()
  }

  @Test
  fun `a released pull request on a manual connection only shows that changes wait`() {
    saveTestData()
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")
    push()
    provider.dismissApproval(first.pullRequestNumber!!)

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a check notices a close and drops the planned push`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    changeEnglish("Hello again")
    currentDateProvider.move(Duration.ofMinutes(1))
    provider.close(first.pullRequestNumber!!)

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.CLOSED)
    mapping.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    mapping.pendingSince.assert.isNull()
    mapping.nextPushAt.assert.isNull()
    mapping.nextCheckAt.assert.isNull()
  }

  @Test
  fun `a check keeps the push of a change made after the close`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.close(first.pullRequestNumber!!)
    currentDateProvider.move(Duration.ofMinutes(1))
    changeEnglish("Hello again")

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.CLOSED)
    mapping.nextPushAt.assert.isNotNull()
  }

  @Test
  fun `a check plans a rebuild only when translation files changed on the target`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    push()
    val readme = provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))

    check()

    mapping().pendingSince.assert.isNull()
    mapping().checkedTargetSha.assert.isEqualTo(readme.sha)

    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\":\"By a developer\"}"))
    check()

    val mapping = mapping()
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt.assert.isNotNull()
    mapping.checkedTargetSha.assert.isEqualTo(readme.sha)
  }

  @Test
  fun `a check does not move a push that is planned already`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    push()
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\":\"By a developer\"}"))
    check()
    val planned = mapping().nextPushAt!!.time

    currentDateProvider.move(Duration.ofMinutes(5))
    check()

    mapping()
      .nextPushAt!!
      .time.assert
      .isEqualTo(planned)
  }

  @Test
  fun `a failing check changes nothing but its next try`() {
    saveTestData()
    push()
    currentDateProvider.move(Duration.ofMinutes(1))
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Bad credentials")

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping.lastError.assert.isNull()
    mapping.nextCheckAt!!
      .time.assert
      .isEqualTo(now.time + 6 * 60_000)
  }

  @Test
  fun `a released pull request plans what waits also when the target changed meanwhile`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")
    gitPushService.pushLocked(testData.branchMapping.self.id)
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\":\"By a developer\"}"))
    check()
    mapping().nextPushAt.assert.isNull()
    provider.dismissApproval(first.pullRequestNumber!!)

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping().nextPushAt.assert.isNotNull()
  }

  @Test
  fun `an approved pull request moved to another base is still left alone`() {
    saveTestData()
    val first = push()
    val tip = headTip()
    provider.approve(first.pullRequestNumber!!)
    provider.seedBranch(repository, "develop", mapOf("README.md" to "readme"))
    provider.pullRequests.single().base = "develop"
    changeEnglish("Hello again")

    val second = push()

    headTip().assert.isEqualTo(tip)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `a pull request moved to another base is still the one a push updates`() {
    saveTestData()
    val first = push()
    val tip = headTip()
    provider.seedBranch(repository, "develop", mapOf("README.md" to "readme"))
    provider.pullRequests.single().base = "develop"
    changeEnglish("Hello again")

    val second = push()

    headTip().assert.isNotEqualTo(tip)
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `a move of the branch that reports a failure is still known as Tolgee's own`() {
    saveTestData()
    push()
    changeEnglish("Hello again")
    provider.failAfterSetBranch = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "timeout")

    val failed = push()
    failed.lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    failed.pushedCommitSha.assert.isEqualTo(headTip())

    val next = push()
    next.lastError.assert.isNull()
    next.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
  }

  @Test
  fun `a rebuild that failed after it moved the branch is not planned again`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    push()
    val target = provider.seedBranch(repository, "main", mapOf("i18n/en.json" to pushed("i18n/en.json")))
    provider.failUpdatePullRequestBody = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    push().lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    val rebuilt = headTip()

    push().lastError.assert.isNull()
    check()

    val mapping = mapping()
    headTip().assert.isEqualTo(rebuilt)
    mapping.checkedTargetSha.assert.isEqualTo(target.sha)
    mapping.pendingSince.assert.isNull()
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a commit that a person adds while a push runs is not replaced`() {
    saveTestData()
    push()
    changeEnglish("Hello again")
    var theirs: String? = null
    provider.beforeCommit = {
      provider.beforeCommit = null
      theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine")).sha
    }

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    headTip().assert.isEqualTo(theirs)
  }

  @Test
  fun `an update of the branch from its target while a push runs does not stop the push`() {
    saveTestData()
    val first = push()
    changeEnglish("Hello again")
    provider.beforeCommit = {
      provider.beforeCommit = null
      provider.updateBranch(repository, first.pullRequestNumber!!)
    }

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pushedCommitSha.assert.isEqualTo(headTip())
    pushed("i18n/en.json").assert.contains("Hello again")
  }

  @Test
  fun `a branch that keeps moving while a push runs fails the push and is not replaced`() {
    saveTestData()
    val first = push()
    changeEnglish("Hello again")
    provider.beforeCommit = { provider.updateBranch(repository, first.pullRequestNumber!!) }

    val second = push()

    second.lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    provider
      .tip(repository, headBranch)!!
      .message.assert
      .isEqualTo("Merge branch")
  }

  @Test
  fun `a commit that a person adds right before the branch is moved is not replaced`() {
    saveTestData()
    push()
    changeEnglish("Hello again")
    var theirs: String? = null
    provider.beforeMove = {
      provider.beforeMove = null
      theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine")).sha
    }

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    headTip().assert.isEqualTo(theirs)
  }

  @Test
  fun `a branch connected again does not take a person's commit as Tolgee's own`() {
    saveTestData()
    val repo = GitRepositoryRef(testData.connection.self.installationId, repository)
    val target = provider.tip(repository, "main")!!
    val tolgees = provider.commitFiles(repo, target.sha, mapOf("i18n/en.json" to "{}"), "i18n: update translations")
    provider.setBranch(repo, headBranch, tolgees)
    provider.openPullRequest(repo, headBranch, "main", "i18n: update translations", "")
    val theirs = provider.commitByPerson(repository, headBranch, mapOf("notes.txt" to "mine"))

    val pushed = push()

    pushed.pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    headTip().assert.isEqualTo(theirs.sha)
  }

  @Test
  fun `a branch connected again takes over the pull request Tolgee opened before`() {
    saveTestData()
    val repo = GitRepositoryRef(testData.connection.self.installationId, repository)
    val target = provider.tip(repository, "main")!!
    val tolgees = provider.commitFiles(repo, target.sha, mapOf("i18n/en.json" to "{}"), "i18n: update translations")
    provider.setBranch(repo, headBranch, tolgees)
    val pullRequest = provider.openPullRequest(repo, headBranch, "main", "i18n: update translations", "")

    val pushed = push()

    pushed.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    pushed.pullRequestNumber.assert.isEqualTo(pullRequest.number)
    pushed.pushedCommitSha.assert.isEqualTo(headTip())
    headTip().assert.isNotEqualTo(tolgees)
  }

  @Test
  fun `a close clears a failure nobody will retry`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    changeEnglish("Hello again")
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    gitPushService.pushLocked(testData.branchMapping.self.id)
    mapping().lastError.assert.isNotNull()
    currentDateProvider.move(Duration.ofMinutes(1))
    provider.close(first.pullRequestNumber!!)

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.CLOSED)
    mapping.lastError.assert.isNull()
    mapping.failedAttempts.assert.isEqualTo(0)
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a confirmed update that changes nothing does not forget a changed target`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to pushed("i18n/en.json")))

    val second = push(GitPushConfirmation.APPROVED)

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    second.checkedTargetSha.assert.isEqualTo(first.checkedTargetSha)

    provider.dismissApproval(first.pullRequestNumber!!)
    check()
    mapping().pendingSince.assert.isNotNull()
  }

  @Test
  fun `a merge is recorded once`() {
    saveTestData()
    val first = push()
    currentDateProvider.move(Duration.ofMinutes(3))
    provider.merge(repository, first.pullRequestNumber!!)

    check()
    check()
    push()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
    mapping.pullRequestMergedAt!!
      .time.assert
      .isEqualTo(now.time + 3 * 60_000)
    mapping.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    mapping.nextCheckAt.assert.isNull()
    val entry = mergeEntries().single()
    entry.authorId.assert.isNull()
    entry.systemActor.assert.isEqualTo(SystemActor.GIT_INTEGRATION)
    entry.meta!!
      .assert
      .containsEntry("provider", "GITHUB")
      .containsEntry("repository", repository)
      .containsEntry("branch", "main")
      .containsEntry("number", first.pullRequestNumber)
      .containsEntry("url", first.pullRequestUrl)
      .containsEntry("count", 4)
  }

  @Test
  fun `a merge shows in the project's activity`() {
    saveTestData()
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)

    check()

    val listed =
      activityService
        .findProjectActivity(testData.project.id, PageRequest.of(0, 20))
        .content
        .single { it.type == ActivityType.GIT_PULL_REQUEST_MERGED }
    listed.systemActor.assert.isEqualTo(SystemActor.GIT_INTEGRATION)
    (listed.params as Map<*, *>)["number"].assert.isEqualTo(first.pullRequestNumber)
  }

  @Test
  fun `a merge removes the branch`() {
    saveTestData()
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)

    check()

    provider.tip(repository, headBranch).assert.isNull()
  }

  @Test
  fun `a merge whose branch is gone already is recorded all the same`() {
    saveTestData()
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)
    provider.deleteBranch(repository, headBranch)

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
    mergeEntries().assert.hasSize(1)
  }

  @Test
  fun `a merge plans the waiting changes by the schedule`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    changeEnglish("Hello again")
    gitPushService.pushLocked(testData.branchMapping.self.id)
    mapping().nextPushAt.assert.isNull()
    provider.merge(repository, first.pullRequestNumber!!)

    check()

    mapping().nextPushAt.assert.isNotNull()
  }

  @Test
  fun `a merge on a manual connection only shows that changes wait`() {
    saveTestData()
    val first = push()
    changeEnglish("Hello again")
    provider.merge(repository, first.pullRequestNumber!!)

    check()

    val mapping = mapping()
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a push that notices the merge opens the next pull request`() {
    saveTestData()
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)
    changeEnglish("Hello again")

    val second = push()

    second.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    second.pullRequestNumber.assert.isNotEqualTo(first.pullRequestNumber)
    second.pullRequestMergedAt.assert.isNull()
    mergeEntries()
      .single()
      .meta!!
      .assert
      .containsEntry("number", first.pullRequestNumber)
  }

  @Test
  fun `an auto-merge pull request is merged at the check, like one a person merged`() {
    saveTestData { setAutoMerge() }
    push()
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
    mapping().mergeBlocker.assert.isNull()
    provider
      .tip(repository, "main")!!
      .files["i18n/en.json"]
      .assert
      .contains("Hello")
    provider.tip(repository, headBranch).assert.isNull()
    mergeEntries().assert.hasSize(1)
  }

  @Test
  fun `an auto-merge pull request is not merged right after a push, before its checks can have started`() {
    saveTestData { setAutoMerge() }
    push()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping().mergeBlocker.assert.isEqualTo(GitMergeBlocker.CHECKS_RUNNING)
  }

  @Test
  fun `an auto-merge pull request that cannot be merged yet says why and is merged later`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.mergeBlockers[first.pullRequestNumber!!] = GitMergeBlocker.CHECKS_FAILED
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    mapping().mergeBlocker.assert.isEqualTo(GitMergeBlocker.CHECKS_FAILED)

    provider.mergeBlockers.clear()
    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
  }

  @Test
  fun `an approved auto-merge pull request is merged, and one a person committed to is not`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, headBranch, mapOf("i18n/en.json" to "by a person"))
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    provider.pullRequests
      .single()
      .merged.assert
      .isFalse()

    push(GitPushConfirmation.REPLACE_COMMITS)
    provider.approve(first.pullRequestNumber!!)
    letChecksStart()
    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
  }

  @Test
  fun `a merge the provider refuses shows as blocked, and what the look found is kept`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.approve(first.pullRequestNumber!!)
    provider.refusesMerges = true
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.APPROVED)
    mapping().mergeBlocker.assert.isEqualTo(GitMergeBlocker.OTHER)
  }

  @Test
  fun `an auto-merge pull request whose branch was updated from its target is merged`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!)
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
  }

  @Test
  fun `a merge commit that brings a file of its own pauses the pull request`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!, mapOf("src/app.ts" to "by a person"))
    letChecksStart()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)
    provider.pullRequests
      .single()
      .merged.assert
      .isFalse()
  }

  @Test
  fun `a merge commit that changes a translation file is not merged at a later check either`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!, mapOf("i18n/en.json" to "{\"hello\":\"Tampered\"}"))
    letChecksStart()

    check()
    check()

    mapping().mergeBlocker.assert.isEqualTo(GitMergeBlocker.OTHER_CHANGES)
    provider.pullRequests
      .single()
      .merged.assert
      .isFalse()
  }

  @Test
  fun `a push that finds nothing to change does not make a changed merge commit mergeable`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!, mapOf("i18n/en.json" to "{\"hello\":\"Tampered\"}"))
    letChecksStart()
    check()

    push()
    check()

    provider.pullRequests
      .single()
      .merged.assert
      .isFalse()
  }

  @Test
  fun `a push does not replace a merge commit that brings a file of its own`() {
    saveTestData()
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    val merge = provider.updateBranch(repository, first.pullRequestNumber!!, mapOf("src/app.ts" to "by a person"))
    changeEnglish("Hello again")

    push()

    headTip().assert.isEqualTo(merge.sha)
    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.PAUSED)

    push(GitPushConfirmation.REPLACE_COMMITS)

    provider
      .tip(repository, headBranch)!!
      .files.assert
      .doesNotContainKey("src/app.ts")
  }

  @Test
  fun `a push by hand brings a pull request up to date that is not merged for being behind`() {
    saveTestData { setAutoMerge() }
    val first = push()
    val target = provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.mergeBlockers[first.pullRequestNumber!!] = GitMergeBlocker.BEHIND
    letChecksStart()
    check()

    push()

    provider
      .tip(repository, headBranch)!!
      .parent.assert
      .isEqualTo(target.sha)
    mapping().checkedTargetSha.assert.isEqualTo(target.sha)
  }

  @Test
  fun `a push by hand rebuilds a pull request that is not merged for a conflict`() {
    saveTestData { setAutoMerge() }
    val first = push()
    val target = provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\":\"By a developer\"}"))
    provider.mergeBlockers[first.pullRequestNumber!!] = GitMergeBlocker.CONFLICT
    letChecksStart()
    check()

    push()

    provider
      .tip(repository, headBranch)!!
      .parent.assert
      .isEqualTo(target.sha)
  }

  @Test
  fun `other changes a pull request is not merged for are replaced only with a confirmation`() {
    saveTestData { setAutoMerge() }
    val first = push()
    val target = provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.updateBranch(repository, first.pullRequestNumber!!, mapOf("src/app.ts" to "by a person"))
    letChecksStart()
    check()
    val withOtherChanges = headTip()

    push()

    headTip().assert.isEqualTo(withOtherChanges)

    push(GitPushConfirmation.REPLACE_COMMITS)

    val head = provider.tip(repository, headBranch)!!
    head.parent.assert.isEqualTo(target.sha)
    head.files.assert.doesNotContainKey("src/app.ts")
  }

  @Test
  fun `a push that is due leaves a pull request alone that is not merged for being behind`() {
    saveTestData { setAutoMerge() }
    val first = push()
    provider.seedBranch(repository, "main", mapOf("README.md" to "changed"))
    provider.mergeBlockers[first.pullRequestNumber!!] = GitMergeBlocker.BEHIND
    letChecksStart()
    check()
    val tip = headTip()

    gitPushService.pushLocked(testData.branchMapping.self.id)

    headTip().assert.isEqualTo(tip)
  }

  @Test
  fun `a merge while translation files changed on the target is followed by a push`() {
    saveTestData {
      setAutoMerge()
      setSchedule(GitPushSchedule.QUIET)
    }
    push()
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\":\"By a developer\"}"))
    letChecksStart()

    check()

    val mapping = mapping()
    mapping.pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
    mapping.pendingSince.assert.isNotNull()
    mapping.nextPushAt.assert.isNotNull()
  }

  @Test
  fun `a pull request without auto-merge is never merged by the check`() {
    saveTestData()
    push()

    check()

    mapping().pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
  }

  @Test
  fun `switching to auto-merge keeps the open pull request and looks at it right away`() {
    saveTestData()
    val first = push()

    val switched = gitPushService.switchMethod(first.id, GitPushMethod.PULL_REQUEST_AUTO_MERGE)

    switched.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    switched.pullRequestState.assert.isEqualTo(GitPullRequestState.OPEN)
    switched.nextCheckAt!!
      .time.assert
      .isEqualTo(now.time)
    provider.pullRequests
      .single()
      .open.assert
      .isTrue()
  }

  private fun comments() = provider.pullRequests.single().comments

  private fun check() = pullRequestTracker.checkLocked(testData.branchMapping.self.id)

  /** An auto-merge pull request is not merged in the first minutes after a push. */
  private fun letChecksStart() {
    setForcedDate(Date(currentDateProvider.date.time + Duration.ofMinutes(3).toMillis()))
  }

  private fun mergeEntries(): List<ActivityRevision> {
    return executeInNewTransaction(platformTransactionManager) {
      entityManager
        .createQuery(
          "from ActivityRevision r where r.projectId = :projectId and r.type = :type",
          ActivityRevision::class.java,
        ).setParameter("projectId", testData.project.id)
        .setParameter("type", ActivityType.GIT_PULL_REQUEST_MERGED)
        .resultList
    }
  }

  private fun saveTestData(prepare: GitIntegrationTestData.() -> Unit = {}) {
    testData = GitIntegrationTestData().apply(prepare)
    testDataService.saveTestData(testData.root)
  }

  private fun push(confirmed: GitPushConfirmation? = null): GitBranchMapping {
    return gitPushService.push(testData.branchMapping.self.id, confirmed)
  }

  private fun mapping(): GitBranchMapping {
    return executeInNewTransaction(platformTransactionManager) {
      branchMappingRepository.findById(testData.branchMapping.self.id).get()
    }
  }

  /** Changes a text and marks the branch as changed, which the mocked listener would do. */
  private fun changeEnglish(text: String) {
    executeInNewTransaction(platformTransactionManager) {
      val key = keyService.find(testData.project.id, "hello", null)!!
      translationService.setForKey(key, mapOf("en" to text))
    }
    executeInNewTransaction(platformTransactionManager) { schedulingService.markChanged(testData.project.id) }
  }

  private fun headTip(): String = provider.tip(repository, headBranch)!!.sha

  private fun pushed(path: String): String = provider.tip(repository, headBranch)!!.files.getValue(path)
}
