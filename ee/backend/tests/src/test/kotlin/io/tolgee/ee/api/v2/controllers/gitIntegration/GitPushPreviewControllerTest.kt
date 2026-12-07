package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.component.SchedulingManager
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean

@Import(InMemoryGitProviderConfiguration::class)
class GitPushPreviewControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  private lateinit var provider: InMemoryGitProvider

  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  private lateinit var changeListener: GitChangeListener

  lateinit var testData: GitIntegrationTestData

  private val connection get() = testData.connection.self
  private val branch get() = testData.branchMapping.self
  private val previewUrl get() = "git-repositories/${connection.id}/branches/${branch.id}/preview"
  private val englishInRepository = """{"hello":"Hi","cart":{"items":"Items"}}"""

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    provider.reset()
    provider.seedBranch("tolgee/app", "main", mapOf("i18n/en.json" to englishInRepository))
    SchedulingManager.cancelAll()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `shows the files a push would change`() {
    performProjectAuthGet(previewUrl).andIsOk.andAssertThatJson {
      node("files").isArray.hasSize(2)
      node("files[0]") {
        node("path").isEqualTo("i18n/cs.json")
        node("before").isNull()
        node("after").isString.contains("Položky").contains("Ahoj")
        node("addedKeys").isEqualTo(2)
      }
      node("files[1]") {
        node("path").isEqualTo("i18n/en.json")
        node("before").isString.isEqualTo(englishInRepository)
        node("after").isString.isEqualTo("""{"hello":"Hello","cart":{"items":"Items"}}""")
        node("tooLarge").isEqualTo(false)
        node("changedKeys").isEqualTo(1)
        node("addedKeys").isEqualTo(0)
      }
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the preview is what the push then commits`() {
    var after = ""
    performProjectAuthGet(previewUrl).andIsOk.andAssertThatJson {
      node("files[1].after").isString.satisfies({ after = it })
    }

    performProjectAuthPost("git-repositories/${connection.id}/branches/${branch.id}/push", null).andIsOk

    provider
      .tip("tolgee/app", GitPushService.pushBranchName(testData.project.id, "main"))!!
      .files["i18n/en.json"]
      .assert
      .isEqualTo(after)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the preview stores nothing`() {
    performProjectAuthGet(previewUrl).andIsOk

    provider.pushedCommits.assert.isEmpty()
    provider.pullRequests.assert.isEmpty()
    val stored = branchMappingRepository.findById(branch.id).get()
    stored.lastPushedAt.assert.isNull()
    stored.pullRequestNumber.assert.isNull()
    stored.lastError.assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a preview of a file that cannot be read answers the cause and stores nothing`() {
    provider.seedBranch("tolgee/app", "main", mapOf("i18n/en.json" to "{"))

    performProjectAuthGet(previewUrl).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_FILE_INVALID)

    branchMappingRepository
      .findById(branch.id)
      .get()
      .lastError.assert
      .isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a file that is too large comes without its content`() {
    val large = """{"hello":"Hi","cart":{"items":"Items"},"big":"${"x".repeat(600_000)}"}"""
    provider.seedBranch("tolgee/app", "main", mapOf("i18n/en.json" to large))

    performProjectAuthGet(previewUrl).andIsOk.andAssertThatJson {
      node("files[1]") {
        node("path").isEqualTo("i18n/en.json")
        node("tooLarge").isEqualTo(true)
        node("before").isNull()
        node("after").isNull()
        node("changedKeys").isEqualTo(1)
      }
    }
  }
}
