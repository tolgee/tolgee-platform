package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.model.notifications.NotificationChannel
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.notification.GitAlertEmailComposer
import io.tolgee.service.notification.NotificationService
import io.tolgee.service.notification.NotificationSettingsService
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
class GitAlertsTest : AbstractSpringTest() {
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
  lateinit var notificationService: NotificationService

  @Autowired
  lateinit var notificationSettingsService: NotificationSettingsService

  @Autowired
  lateinit var emailComposer: GitAlertEmailComposer

  @Autowired
  lateinit var provider: InMemoryGitProvider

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
  fun `lost access is told at once, and once`() {
    saveWithFirstCommit()
    provider.unreachableRepositories.add(repository)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)
    gitPushService.pushLocked(mappingId)

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING)
  }

  @Test
  fun `a failure that may pass is told after the third try`() {
    saveWithFirstCommit()
    changeInTolgee()

    failingPush()
    failingPush()

    alertsOf(testData.manager).assert.isEmpty()

    failingPush()
    failingPush()

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING)
  }

  @Test
  fun `a run of failures of different kinds is told once`() {
    saveWithFirstCommit()
    changeInTolgee()
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Not Found")
    gitPushService.pushLocked(mappingId)

    failingPush()
    failingPush()
    failingPush()

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING)
  }

  @Test
  fun `a paused branch that cannot be looked at is told once`() {
    saveWithFirstCommit()
    provider.seedBranch(
      repository,
      "main",
      mapOf(english to target.files.getValue(english).replace("\"Hello\"", "\"Hi from Git\"")),
    )
    gitPushService.checkBranches(testData.project.id)
    provider.unreachableRepositories.add(repository)

    gitPushService.checkBranches(testData.project.id, thorough = true)
    gitPushService.pushLocked(mappingId)
    gitPushService.checkBranches(testData.project.id, thorough = true)

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING, NotificationType.GIT_UPDATES_PAUSED)
  }

  @Test
  fun `a failure after a push that went through is a new incident`() {
    saveWithFirstCommit()
    provider.unreachableRepositories.add(repository)
    changeInTolgee()
    gitPushService.pushLocked(mappingId)
    provider.unreachableRepositories.clear()
    gitPushService.pushLocked(mappingId)
    provider.unreachableRepositories.add(repository)
    changeInTolgee("Changed again")

    gitPushService.pushLocked(mappingId)

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING, NotificationType.GIT_PUSH_FAILING)
  }

  @Test
  fun `a branch paused for an edit in Git is told once`() {
    saveWithFirstCommit()
    provider.seedBranch(
      repository,
      "main",
      mapOf(english to target.files.getValue(english).replace("\"Hello\"", "\"Hi from Git\"")),
    )
    changeInTolgee()

    gitPushService.pushLocked(mappingId)
    gitPushService.checkBranches(testData.project.id, thorough = true)

    assertAlerts(testData.manager, NotificationType.GIT_UPDATES_PAUSED)
  }

  @Test
  fun `a pull request someone committed to is told`() {
    save()
    gitPushService.push(mappingId)
    provider.commitByPerson(repository, head, mapOf("src/app.ts" to "by a person"))

    pullRequestTracker.checkLocked(mappingId)

    assertAlerts(testData.manager, NotificationType.GIT_UPDATES_PAUSED)
    assertNamesTheBranch(testData.manager)
  }

  @Test
  fun `a failing push names the repository and the branch, in the email too`() {
    saveWithFirstCommit()
    provider.unreachableRepositories.add(repository)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    assertAlerts(testData.manager, NotificationType.GIT_PUSH_FAILING)
    assertNamesTheBranch(testData.manager)
  }

  @Test
  fun `only people who can manage Git are told`() {
    saveWithFirstCommit()
    provider.unreachableRepositories.add(repository)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    assertAlerts(testData.user, NotificationType.GIT_PUSH_FAILING)
    alertsOf(testData.pusher).assert.isEmpty()
  }

  @Test
  fun `the bell can be switched off for the group`() {
    saveWithFirstCommit()
    executeInNewTransaction(platformTransactionManager) {
      notificationSettingsService.save(
        testData.manager,
        NotificationTypeGroup.GIT_INTEGRATION,
        NotificationChannel.IN_APP,
        enabled = false,
      )
    }
    provider.unreachableRepositories.add(repository)
    changeInTolgee()

    gitPushService.pushLocked(mappingId)

    assertAlerts(testData.user, NotificationType.GIT_PUSH_FAILING)
    alertsOf(testData.manager).assert.isEmpty()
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

  private fun failingPush() {
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "Bad gateway")
    gitPushService.pushLocked(mappingId)
  }

  /** The listener that marks the branch in the application is replaced by a mock here. */
  private fun changeInTolgee(text: String = "Changed in Tolgee") {
    executeInNewTransaction(platformTransactionManager) {
      val key = keyService.find(testData.project.id, "cart.items", null)!!
      translationService.setForKey(key, mapOf("en" to text))
      schedulingService.markChanged(testData.project.id)
    }
  }

  /** Alerts are sent apart from the push, so the test waits for them. */
  private fun assertAlerts(
    user: UserAccount,
    vararg types: NotificationType,
  ) {
    waitForNotThrowing(timeout = 10_000) { alertsOf(user).assert.containsExactlyInAnyOrder(*types) }
  }

  private fun assertNamesTheBranch(user: UserAccount) {
    executeInNewTransaction(platformTransactionManager) {
      val alert = notificationService.getNotifications(user.id).content.single()
      alert.gitRepository.assert.isEqualTo(repository)
      alert.gitBranch.assert.isEqualTo("main")
      emailComposer.composeEmail(alert).assert.contains("the branch main of $repository")
    }
  }

  private fun alertsOf(user: UserAccount): List<NotificationType> {
    return executeInNewTransaction(platformTransactionManager) {
      notificationService
        .getNotifications(user.id)
        .content
        .map { it.type }
        .filter { it.group == NotificationTypeGroup.GIT_INTEGRATION }
    }
  }
}
