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
import io.tolgee.ee.service.gitIntegration.GitPushSchedulingService
import io.tolgee.ee.service.gitIntegration.GitPushService
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.model.gitIntegration.GitBranchMapping
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.service.branching.BranchService
import io.tolgee.service.project.ProjectHardDeletingService
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions

@Import(InMemoryGitProviderConfiguration::class)
class GitBranchMappingControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  private lateinit var provider: InMemoryGitProvider

  @Autowired
  private lateinit var schedulingService: GitPushSchedulingService

  @Autowired
  private lateinit var gitPushService: GitPushService

  @Autowired
  private lateinit var branchService: BranchService

  @Autowired
  private lateinit var projectHardDeletingService: ProjectHardDeletingService

  /** Saving the test data is a change too; the listener would mark the branches at a time of its own. */
  @MockitoBean
  private lateinit var changeListener: GitChangeListener

  lateinit var testData: GitIntegrationTestData

  private val projectId get() = testData.project.id
  private val branchesUrl get() = "git-repositories/${testData.connection.self.id}/branches"
  private val defaultRow get() = testData.branchMapping.self
  private val rows get() = branchMappingRepository.findAllByProjectId(projectId).sortedBy { it.id }
  private val featureRow get() = rows.single { it.id != defaultRow.id }

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    testData.addFeatureBranch()
    testData.setSchedule(GitPushSchedule.QUIET)
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION, Feature.BRANCHING)
    provider.reset()
    provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "readme"))
    provider.seedBranch("tolgee/app", "feature", mapOf("README.md" to "readme"))
    // A connected branch is due at once; the real checker must not push it behind the test's back.
    SchedulingManager.cancelAll()
  }

  @AfterEach
  fun cleanup() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `adds a Tolgee branch, which is due for its first push`() {
    add().andIsOk.andAssertThatJson {
      node("tolgeeBranchName").isEqualTo("feature")
      node("tolgeeBranchId").isEqualTo(testData.featureBranch.id)
      node("gitBranch").isEqualTo("feature")
      node("nextPushAt").isNumber
      node("hasPendingChanges").isEqualTo(false)
    }

    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections[0].branches").isArray.hasSize(2)
      node("_embedded.gitRepositoryConnections[0].branches[0].tolgeeBranchName").isNull()
      node("_embedded.gitRepositoryConnections[0].branches[1].tolgeeBranchName").isEqualTo("feature")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses a Tolgee branch or a Git branch that is connected already`() {
    add(gitBranch = "main").andIsBadRequest.andHasErrorMessage(Message.GIT_BRANCH_ALREADY_CONNECTED)
    add(tolgeeBranchId = testData.mainBranch.id, gitBranch = "other")
      .andIsBadRequest
      .andHasErrorMessage(Message.GIT_BRANCH_ALREADY_CONNECTED)
    add().andIsOk

    add(gitBranch = "other").andIsBadRequest.andHasErrorMessage(Message.GIT_BRANCH_ALREADY_CONNECTED)
    add(tolgeeBranchId = 0).andIsNotFound
    rows.assert.hasSize(2)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `changing the Git branch starts the row again`() {
    add().andIsOk
    val before = featureRow.id

    performProjectAuthPut("$branchesUrl/$before", mapOf("gitBranch" to "release")).andIsOk.andAssertThatJson {
      node("gitBranch").isEqualTo("release")
      node("tolgeeBranchName").isEqualTo("feature")
      node("nextPushAt").isNumber
    }

    featureRow.id.assert.isNotEqualTo(before)
    performProjectAuthPut("$branchesUrl/${featureRow.id}", mapOf("gitBranch" to "main"))
      .andIsBadRequest
      .andHasErrorMessage(Message.GIT_BRANCH_ALREADY_CONNECTED)
    performProjectAuthPut("$branchesUrl/${defaultRow.id}", mapOf("gitBranch" to "develop"))
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `disconnects a branch, and the default one only with the repository`() {
    add().andIsOk

    performProjectAuthDelete("$branchesUrl/${featureRow.id}").andIsOk
    performProjectAuthDelete("$branchesUrl/${defaultRow.id}")
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)

    rows.map { it.id }.assert.containsExactly(defaultRow.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a deleted Tolgee branch takes its row with it`() {
    add().andIsOk

    branchService.deleteBranch(projectId, testData.featureBranch.id)

    rows.map { it.id }.assert.containsExactly(defaultRow.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `only the rows of the changed Tolgee branch wait`() {
    add().andIsOk

    schedulingService.markChanged(projectId, setOf(testData.featureBranch.id))

    featureRow.pendingSince.assert.isNotNull()
    row(defaultRow.id).pendingSince.assert.isNull()

    schedulingService.markChanged(projectId, setOf(testData.mainBranch.id))

    row(defaultRow.id).pendingSince.assert.isNotNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a change that is not in one branch makes every row wait`() {
    add().andIsOk

    schedulingService.markChanged(projectId, null)

    rows.map { it.pendingSince }.assert.doesNotContainNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a project with a branch row can be deleted for good`() {
    add().andIsOk

    projectHardDeletingService.hardDeleteProject(projectService.get(projectId))

    rows.assert.isEmpty()
    projectService.find(projectId).assert.isNull()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `each row pushes the texts of its own Tolgee branch`() {
    add().andIsOk

    gitPushService.push(featureRow.id)
    gitPushService.push(defaultRow.id)

    pushed("feature").assert.contains("Feature text").doesNotContain("Hello")
    pushed("main").assert.contains("Hello").doesNotContain("Feature text")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `needs branching and the permission to manage Git`() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    add().andIsBadRequest
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION, Feature.BRANCHING)

    loginAsUser(testData.pusher)

    performAuthPost(projectUrl(branchesUrl), request()).andIsForbidden
    performAuthDelete(projectUrl("$branchesUrl/${defaultRow.id}"), null).andIsForbidden
    rows.assert.hasSize(1)
  }

  private fun add(
    tolgeeBranchId: Long = testData.featureBranch.id,
    gitBranch: String = "feature",
  ): ResultActions = performProjectAuthPost(branchesUrl, request(tolgeeBranchId, gitBranch))

  private fun request(
    tolgeeBranchId: Long = testData.featureBranch.id,
    gitBranch: String = "feature",
  ) = mapOf("tolgeeBranchId" to tolgeeBranchId, "gitBranch" to gitBranch)

  private fun row(id: Long): GitBranchMapping = branchMappingRepository.findById(id).get()

  private fun pushed(gitBranch: String): String {
    val head = GitPushService.pushBranchName(projectId, gitBranch)
    return provider.tip("tolgee/app", head)!!.files.getValue("i18n/en.json")
  }

  private fun projectUrl(path: String) = "/v2/projects/$projectId/$path"
}
