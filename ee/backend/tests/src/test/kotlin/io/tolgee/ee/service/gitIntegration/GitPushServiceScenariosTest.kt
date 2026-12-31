package io.tolgee.ee.service.gitIntegration

import io.tolgee.AbstractSpringTest
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.dtos.request.export.ExportParams
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.service.export.ExportService
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import java.time.Duration
import java.util.Date

/** Pushes that need test data of their own; the first line of each test says which. */
@SpringBootTest
@Import(InMemoryGitProviderConfiguration::class)
class GitPushServiceScenariosTest : AbstractSpringTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var gitPushService: GitPushService

  @Autowired
  lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  lateinit var provider: InMemoryGitProvider

  @Autowired
  lateinit var exportService: ExportService

  lateinit var testData: GitIntegrationTestData

  private val repository = "tolgee/app"
  private val now = Date()

  @BeforeEach
  fun setup() {
    setForcedDate(now)
    provider.reset()
    provider.seedBranch(repository, "main", mapOf("README.md" to "readme"))
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a language tag cannot move a file out of the folder`() {
    saveTestData { addLanguageWithPathInTag() }

    val mapping = push()

    mapping.lastError.assert.isEqualTo(Message.GIT_FILE_PATH_INVALID)
    mapping.lastErrorDetail.assert.isEqualTo(GitIntegrationTestData.PATH_LANGUAGE_TAG)
    provider.pushedCommits.assert.isEmpty()
    provider.pullRequests.assert.isEmpty()
  }

  @Test
  fun `array items of a nested file are patched in place`() {
    saveTestData { addArrayKeys() }
    provider.seedBranch(
      repository,
      "main",
      mapOf(
        "i18n/en.json" to """{"hello":"Hello","cart":{"items":"Items"},"steps":["One","Old","Three"]}""",
        "i18n/cs.json" to """{"hello":"Ahoj","cart":{"items":"Položky"}}""",
      ),
    )

    push().lastError.assert.isNull()

    provider
      .tip(repository, GitPushService.pushBranchName(testData.project.id, "main"))!!
      .files["i18n/en.json"]
      .assert
      .isEqualTo("""{"hello":"Hello","cart":{"items":"Items"},"steps":["One","Two","Three"]}""")
  }

  @Test
  fun `an array item too far after the others stops the push instead of taking another place`() {
    saveTestData { addFarArrayItem() }
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to """{"steps":["Zero"]}"""))

    val mapping = push()

    mapping.lastError.assert.isEqualTo(Message.GIT_ARRAY_TOO_SPARSE)
    mapping.lastErrorDetail.assert.isEqualTo("steps")
    provider.pushedCommits.assert.isEmpty()
  }

  @Test
  fun `an array item outside the connection's states keeps its place and the items after it`() {
    saveTestData {
      addArrayKeys(notReviewedItem = 1)
      setReviewedOnly()
    }
    seed(en = """{"hello":"Hello","cart":{"items":"Items"},"steps":["Old one","Old two","Old three"]}""")

    push().lastError.assert.isNull()

    pushed("i18n/en.json")
      .assert
      .isEqualTo("""{"hello":"Hello","cart":{"items":"Items"},"steps":["One","Old two","Three"]}""")
  }

  @Test
  fun `an array item that is not pushed is null in a new file`() {
    saveTestData {
      addArrayKeys(notReviewedItem = 1)
      setReviewedOnly()
    }

    push().lastError.assert.isNull()

    val english = jacksonObjectMapper().readValue<Map<String, Any?>>(pushed("i18n/en.json"))
    english.assert.containsEntry("steps", listOf("One", null, "Three"))
  }

  @Test
  fun `a string outside the connection's states is not pushed`() {
    saveTestData { setReviewedOnly() }

    push().lastError.assert.isNull()

    provider.pushedCommits.assert.isEmpty()
  }

  @Test
  fun `a first push writes the exported file as it is`() {
    saveTestData()

    push().lastError.assert.isNull()

    val exported =
      executeInNewTransaction(platformTransactionManager) {
        exportService
          .export(testData.project.id, ExportParams(fileStructureTemplate = "i18n/{languageTag}.json"))
          .mapValues { (_, stream) -> stream.readBytes().toString(Charsets.UTF_8) }
      }
    pushed("i18n/en.json").assert.isEqualTo(exported.getValue("i18n/en.json"))
  }

  @Test
  fun `a pull request that is already current counts as pushed`() {
    saveTestData { addSameBranchAgain() }
    val first = push()

    val second = gitPushService.push(testData.sameBranchAgain.self.id)

    second.pullRequestNumber.assert.isEqualTo(first.pullRequestNumber)
    second.lastPushedAt.assert.isNotNull()
  }

  @Test
  fun `a failure counts the attempt and schedules the retry`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }

    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    val first = push()
    first.failedAttempts.assert.isEqualTo(1)
    first.lastFailedAt!!
      .time.assert
      .isEqualTo(now.time)
    first.nextPushAt!!
      .time.assert
      .isEqualTo(after(5))

    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")
    val second = push()
    second.failedAttempts.assert.isEqualTo(2)
    second.nextPushAt!!
      .time.assert
      .isEqualTo(after(15))

    val third = push()
    third.failedAttempts.assert.isEqualTo(0)
    third.lastFailedAt.assert.isNull()
    third.nextPushAt.assert.isNull()
  }

  @Test
  fun `an unexpected failure is stored and retried like any other`() {
    saveTestData { setSchedule(GitPushSchedule.QUIET) }
    provider.failNextCall = IllegalStateException("unexpected answer")

    val mapping = push()

    mapping.lastError.assert.isEqualTo(Message.GIT_PROVIDER_REQUEST_FAILED)
    mapping.failedAttempts.assert.isEqualTo(1)
    mapping.nextPushAt!!
      .time.assert
      .isEqualTo(after(5))
  }

  @Test
  fun `a manual branch is not scheduled after a failure`() {
    saveTestData()
    provider.failNextCall = GitProviderException(Message.GIT_PROVIDER_REQUEST_FAILED, "boom")

    val mapping = push()

    mapping.failedAttempts.assert.isEqualTo(1)
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a success clears what waits`() {
    saveTestData { setPending(since = now, nextPushAt = now) }

    val mapping = push()

    mapping.pendingSince.assert.isNull()
    mapping.nextPushAt.assert.isNull()
  }

  @Test
  fun `a change during the push stays scheduled`() {
    val during = Date(now.time + 1000)
    saveTestData {
      setSchedule(GitPushSchedule.QUIET)
      setPending(since = Date(now.time - Duration.ofMinutes(10).toMillis()))
    }
    provider.beforeCommit = {
      setForcedDate(during)
      schedulingService.markChanged(testData.project.id)
    }

    val mapping = push()

    mapping.lastError.assert.isNull()
    mapping.pendingSince!!
      .time.assert
      .isEqualTo(during.time)
    mapping.nextPushAt!!
      .time.assert
      .isEqualTo(during.time + Duration.ofMinutes(15).toMillis())
  }

  private fun saveTestData(prepare: GitIntegrationTestData.() -> Unit = {}) {
    testData = GitIntegrationTestData().apply(prepare)
    testDataService.saveTestData(testData.root)
  }

  private fun push(): GitBranchMapping = gitPushService.push(testData.branchMapping.self.id)

  /** What the repository holds on the target branch before the push. */
  private fun seed(en: String) {
    provider.seedBranch(repository, "main", mapOf("i18n/en.json" to en))
  }

  private fun pushed(path: String): String {
    return provider
      .tip(repository, GitPushService.pushBranchName(testData.project.id, "main"))!!
      .files
      .getValue(path)
  }

  private fun after(minutes: Long) = now.time + Duration.ofMinutes(minutes).toMillis()
}
