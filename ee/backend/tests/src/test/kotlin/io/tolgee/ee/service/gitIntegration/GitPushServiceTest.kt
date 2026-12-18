package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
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
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Duration
import java.util.Date

@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitPushServiceTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var gitPushService: GitPushService

  @Autowired
  lateinit var provider: InMemoryGitProvider

  @Autowired
  lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  lateinit var connectionService: GitRepositoryConnectionService

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val headBranch get() = "tolgee/${testData.project.id}/main"

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    testDataService.saveTestData(testData.root)
    provider.reset()
    provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `first push to an empty repository creates the files and a pull request`() {
    val mapping = push()

    val head = provider.tip(repository, headBranch)!!
    head.parent.assert.isEqualTo(provider.tip(repository, "main")!!.sha)
    head.files.keys.assert
      .containsExactlyInAnyOrder("README.md", "i18n/en.json", "i18n/cs.json")
    head.files["i18n/en.json"]
      .assert
      .contains("\"hello\": \"Hello\"")
      .contains("\"items\": \"Items\"")
    head.files["i18n/cs.json"].assert.contains("\"hello\": \"Ahoj\"")

    val pullRequest = provider.pullRequests.single()
    pullRequest.head.assert.isEqualTo(headBranch)
    pullRequest.base.assert.isEqualTo("main")

    mapping.pullRequestNumber.assert.isEqualTo(pullRequest.number)
    mapping.pullRequestUrl.assert.isEqualTo("https://git.example/pull/${pullRequest.number}")
    mapping.lastPushedAt.assert.isNotNull()
    mapping.lastError.assert.isNull()
    mapping.lastErrorDetail.assert.isNull()
  }

  @Test
  fun `only changed strings are written`() {
    val seededEnglish =
      "{\n    \"hello\": \"Hi\",\n    \"dev\": {\n        \"only\": \"x\"\n    },\n" +
        "    \"cart\": {\n        \"items\": \"Items\"\n    }\n}\n"
    val seededCzech = "{\"hello\":\"Ahoj\",\"cart\":{\"items\":\"Položky\"}}"
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to seededEnglish, "i18n/cs.json" to seededCzech))

    push()

    val head = provider.tip(repository, headBranch)!!
    head.files["i18n/en.json"].assert.isEqualTo(seededEnglish.replace("\"Hi\"", "\"Hello\""))
    head.files["i18n/cs.json"].assert.isEqualTo(seededCzech)
    provider.pushedCommits.assert.hasSize(1)
  }

  @Test
  fun `an empty file is filled like a missing one`() {
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "", "i18n/cs.json" to "\n"))

    val mapping = push()

    mapping.lastError.assert.isNull()
    val head = provider.tip(repository, headBranch)!!
    head.files["i18n/en.json"].assert.contains("\"hello\": \"Hello\"")
    head.files["i18n/cs.json"].assert.contains("\"hello\": \"Ahoj\"")
  }

  @Test
  fun `the pull request lists the keys deleted in Tolgee that stay in the files`() {
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)
    provider.commitByPerson(
      repository,
      "main",
      mapOf(
        "i18n/en.json" to
          provider
            .tip(
              repository,
              "main",
            )!!
            .files["i18n/en.json"]!!
            .replace("{", "{\"dev\": \"Mine\","),
      ),
    )
    deleteKey("hello")
    setEnglish("cart.items", "More items")

    push()

    val files = provider.tip(repository, headBranch)!!.files
    files["i18n/en.json"].assert.contains("\"hello\": \"Hello\"")
    files["i18n/cs.json"].assert.contains("\"hello\": \"Ahoj\"")
    provider.pullRequests
      .last()
      .body.assert
      .contains("deleted in Tolgee")
      .contains("- `hello`")
      .doesNotContain("`dev`")
      .doesNotContain("`cart.items`")
  }

  @Test
  fun `nothing changed means no commit`() {
    provider.seedBranch(
      repository,
      "main",
      mapOf(
        "i18n/en.json" to "{\"hello\":\"Hello\",\"cart\":{\"items\":\"Items\"}}",
        "i18n/cs.json" to "{\"hello\":\"Ahoj\",\"cart\":{\"items\":\"Položky\"}}",
      ),
    )

    val mapping = push()

    provider.pushedCommits.assert.isEmpty()
    provider.pullRequests.assert.isEmpty()
    provider.tip(repository, headBranch).assert.isNull()
    mapping.lastPushedAt.assert.isNotNull()
    mapping.pullRequestNumber.assert.isNull()
    mapping.lastError.assert.isNull()
  }

  @Test
  fun `an open pull request is reused`() {
    val first = push()
    setEnglish("hello", "Hello again")

    val second = push()

    provider.pullRequests.assert.hasSize(1)
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    provider
      .tip(repository, headBranch)!!
      .files["i18n/en.json"]
      .assert
      .contains("Hello again")
  }

  @Test
  fun `a merged pull request is replaced by a new one`() {
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)
    setEnglish("hello", "Hello again")

    val second = push()

    provider.pullRequests.assert.hasSize(2)
    second.pullRequestNumber.assert.isNotEqualTo(first.pullRequestNumber)
    val newHead = provider.tip(repository, headBranch)!!
    newHead.parent.assert.isEqualTo(provider.tip(repository, "main")!!.sha)
    newHead.files["i18n/en.json"].assert.contains("Hello again")
  }

  @Test
  fun `a merged pull request with nothing new leaves the branch up to date`() {
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)

    val second = push()

    provider.pushedCommits.assert.hasSize(1)
    second.pullRequestState.assert.isEqualTo(GitPullRequestState.MERGED)
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    second.nextCheckAt.assert.isNull()
  }

  @Test
  fun `the branch is rebuilt from the target tip`() {
    push()
    val newTip = provider.seedBranch(repository, "main", mapOf("src/app.kt" to "code"))
    setEnglish("hello", "Hello again")

    push()

    val head = provider.tip(repository, headBranch)!!
    head.parent.assert.isEqualTo(newTip.sha)
    head.files.keys.assert
      .contains("src/app.kt")
  }

  @Test
  fun `invalid JSON in the repository stores the cause`() {
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{"))

    val mapping = push()

    mapping.lastError.assert.isEqualTo(Message.GIT_REPOSITORY_FILE_INVALID)
    mapping.lastErrorDetail.assert.isEqualTo("i18n/en.json")
    provider.pushedCommits.assert.isEmpty()
    provider.pullRequests.assert.isEmpty()
  }

  @Test
  fun `a structure conflict stores the cause`() {
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to "{\"hello\": {\"x\": \"y\"}}"))

    val mapping = push()

    mapping.lastError.assert.isEqualTo(Message.GIT_REPOSITORY_FILE_CONFLICT)
    mapping.lastErrorDetail.assert.isEqualTo("i18n/en.json")
    provider.pushedCommits.assert.isEmpty()
  }

  @Test
  fun `a provider failure stores the cause and keeps what was known`() {
    val first = push()
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Bad credentials")

    val second = push()

    second.lastError.assert.isEqualTo(Message.GIT_PROVIDER_ACCESS_LOST)
    second.lastErrorDetail.assert.isEqualTo("Bad credentials")
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    second.lastPushedAt!!
      .time.assert
      .isEqualTo(first.lastPushedAt!!.time)
  }

  @Test
  fun `a successful push clears an earlier failure`() {
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, "Bad credentials")
    push().lastError.assert.isNotNull()

    val mapping = push()

    mapping.lastError.assert.isNull()
    mapping.lastErrorDetail.assert.isNull()
  }

  @Test
  fun `the pull request says what changed in each file`() {
    push()
    val pullRequest = provider.pullRequests.single()
    pullRequest.title.assert.isEqualTo("i18n: update translations")
    pullRequest.body.assert
      .contains("- `i18n/en.json`: 0 changed, 2 added")
      .contains("- `i18n/cs.json`: 0 changed, 2 added")

    setEnglish("hello", "Hello again")
    push()

    pullRequest.body.assert
      .contains("- `i18n/en.json`: 0 changed, 2 added")
      .contains("- `i18n/cs.json`: 0 changed, 2 added")
    provider.merge(repository, pullRequest.number)
    setEnglish("hello", "Hello once more")
    push()

    provider.pullRequests
      .last()
      .body.assert
      .contains("- `i18n/en.json`: 1 changed, 0 added")
      .doesNotContain("cs.json")
  }

  @Test
  fun `nothing to change closes the open pull request`() {
    val first = push()
    provider.seedBranch(repository, "main", provider.tip(repository, headBranch)!!.files)

    val second = push()

    provider.pullRequests
      .single { it.number == first.pullRequestNumber }
      .open.assert
      .isFalse()
    second.pullRequestNumber.assert.isNull()
    second.lastError.assert.isNull()
  }

  @Test
  fun `a push remembers how many strings its pull request holds`() {
    push().pullRequestChanges.assert.isEqualTo(4)

    provider.merge(repository, provider.pullRequests.single().number)
    push().pullRequestChanges.assert.isEqualTo(0)

    setEnglish("hello", "Hello once more")
    push().pullRequestChanges.assert.isEqualTo(1)
  }

  @Test
  fun `a push with the same files leaves the open pull request alone`() {
    setForcedDate(Date())
    val first = push()
    val tip = provider.tip(repository, headBranch)!!.sha
    currentDateProvider.move(Duration.ofMinutes(5))

    val second = push()

    provider
      .tip(repository, headBranch)!!
      .sha.assert
      .isEqualTo(tip)
    second.lastPushedAt!!
      .time.assert
      .isEqualTo(first.lastPushedAt!!.time)
    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    second.lastError.assert.isNull()
  }

  @Test
  fun `a preview after a push shows nothing`() {
    push()

    preview().assert.isEmpty()
  }

  @Test
  fun `a preview with an open pull request shows what changed since the push`() {
    push()
    setEnglish("hello", "Hello again")
    markChanged()

    val english = preview().single { it.path == "i18n/en.json" }

    english.before.assert.contains("\"hello\": \"Hello\"")
    english.after.assert.contains("\"hello\": \"Hello again\"")
  }

  @Test
  fun `a preview shows a file going back when Tolgee matches the repository again`() {
    val seededEnglish = "{\"hello\":\"Hi\",\"cart\":{\"items\":\"Items\"}}"
    val seededCzech = "{\"hello\":\"Ahoj\",\"cart\":{\"items\":\"Položky\"}}"
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to seededEnglish, "i18n/cs.json" to seededCzech))
    push()
    setEnglish("hello", "Hi")
    markChanged()

    val file = preview().single()

    file.path.assert.isEqualTo("i18n/en.json")
    file.before.assert.contains("Hello")
    file.after.assert.isEqualTo(seededEnglish)
  }

  @Test
  fun `a target branch whose translation files changed rebuilds the pull request`() {
    push()
    val oldTip = provider.tip(repository, headBranch)!!.sha
    val english = provider.tip(repository, headBranch)!!.files.getValue("i18n/en.json")
    val newMain = provider.seedBranch(repository, "main", mapOf("i18n/en.json" to english.replace("Hello", "Hi")))

    push()

    val head = provider.tip(repository, headBranch)!!
    head.sha.assert.isNotEqualTo(oldTip)
    head.parent.assert.isEqualTo(newMain.sha)
    head.files
      .getValue("i18n/en.json")
      .assert
      .contains("Hello")
    provider.pullRequests.assert.hasSize(1)
  }

  @Test
  fun `a deleted Tolgee branch is created again`() {
    val first = push()
    provider.merge(repository, first.pullRequestNumber!!)
    provider.deleteBranch(repository, headBranch)
    setEnglish("hello", "Hello again")

    push()

    provider.tip(repository, headBranch).assert.isNotNull()
    provider.pullRequests
      .filter { it.open }
      .assert
      .hasSize(1)
  }

  @Test
  fun `a branch disconnected during the push is not an error`() {
    val mappingId = testData.branchMapping.self.id
    provider.beforeCommit = {
      connectionService.delete(testData.project.id, testData.connection.self.id)
    }

    gitPushService.pushLocked(mappingId)

    branchMappingRepository.existsById(mappingId).assert.isFalse()
    gitPushService.pushLocked(mappingId).assert.isFalse()
  }

  @Test
  fun `no database transaction is open while the provider is called`() {
    var transactionOpen: Boolean? = null
    provider.beforeCommit = { transactionOpen = TransactionSynchronizationManager.isActualTransactionActive() }

    push()

    transactionOpen.assert.isEqualTo(false)
  }

  private fun push(): GitBranchMapping = gitPushService.push(testData.branchMapping.self.id)

  private fun preview() = gitPushService.preview(testData.branchMapping.self.id)

  /** The listener that does this in the application is replaced by a mock here. */
  private fun markChanged() {
    executeInNewTransaction(platformTransactionManager) { schedulingService.markChanged(testData.project.id) }
  }

  private fun deleteKey(keyName: String) {
    executeInNewTransaction(platformTransactionManager) {
      keyService.softDeleteMultiple(listOf(keyService.find(testData.project.id, keyName, null)!!.id))
    }
  }

  private fun setEnglish(
    keyName: String,
    text: String,
  ) {
    executeInNewTransaction(platformTransactionManager) {
      val key = keyService.find(testData.project.id, keyName, null)!!
      translationService.setForKey(key, mapOf("en" to text))
    }
  }
}
