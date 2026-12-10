package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitBranchInfo
import io.tolgee.ee.component.gitIntegration.GitHubProvider
import io.tolgee.ee.component.gitIntegration.GitHubRepository
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.gitIntegration.GitAvailableRepository
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitAvailableRepositoryRepository
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.security.authentication.JwtService
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.web.util.UriComponentsBuilder
import java.util.Date

class GitHubConnectControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var availableRepositoryRepository: GitAvailableRepositoryRepository

  @Autowired
  private lateinit var connectionRepository: GitRepositoryConnectionRepository

  @MockitoBean
  @Autowired
  private lateinit var gitHubProvider: GitHubProvider

  lateinit var testData: GitIntegrationTestData

  private val appRepositoryId get() = testData.availableRepository.self.repositoryId

  private val organizationId get() = testData.project.organizationOwner.id

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    projectSupplier = { testData.projectBuilder.self }
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    configureGitHubApp("set")
    Mockito.reset(gitHubProvider)
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    configureGitHubApp(null)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns GitHub's sign-in address with a state`() {
    val url = getUrl("authorize-url")
    url.assert.startsWith("https://github.com/login/oauth/authorize?")
    queryParam(url, "client_id").assert.isEqualTo("set-client-id")
    queryParam(url, "state").assert.isNotBlank()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `returns the app's install address with a state`() {
    val url = getUrl("install-url")
    url.assert.startsWith("https://github.com/apps/set-app-slug/installations/new?")
    queryParam(url, "state").assert.isNotBlank()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `coming back from GitHub adds the user's repositories to the organization's list`() {
    mockGitHub(GitHubRepository(3001, "tolgee/new", 77, "trunk"))

    performReturn(state()).andIsOk

    val added = list().single { it.repositoryId == 3001L }
    added.fullName.assert.isEqualTo("tolgee/new")
    added.installationId.assert.isEqualTo(77)
    added.defaultBranch.assert.isEqualTo("trunk")
    executeInNewTransaction {
      availableRepositoryRepository
        .findById(added.id)
        .get()
        .addedBy!!
        .id.assert
        .isEqualTo(testData.user.id)
    }
    performProjectAuthGet("git-integration/github/repositories").andIsOk.andAssertThatJson {
      node("[0].id").isEqualTo(appRepositoryId)
      node("[0].fullName").isEqualTo("tolgee/app")
      node("[0].defaultBranch").isEqualTo("main")
      node("[1].fullName").isEqualTo("tolgee/new")
      node("[2].fullName").isEqualTo("tolgee/web")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `coming back again updates known repositories and removes none`() {
    mockGitHub(
      GitHubRepository(appRepositoryId, "tolgee/renamed", 79, "develop"),
      GitHubRepository(3001, "tolgee/new", 77, "main"),
    )

    performReturn(state()).andIsOk
    performReturn(state()).andIsOk

    val list = list()
    list.map { it.fullName }.assert.containsExactlyInAnyOrder("tolgee/renamed", "tolgee/web", "tolgee/new")
    val renamed = list.single { it.repositoryId == appRepositoryId }
    renamed.installationId.assert.isEqualTo(79)
    renamed.defaultBranch.assert.isEqualTo("develop")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the return gives the project's connections the new installation and name`() {
    mockGitHub(GitHubRepository(appRepositoryId, "tolgee/app-renamed", 99, "main"))

    performReturn(state()).andIsOk

    executeInNewTransaction {
      val connection = connectionRepository.findById(testData.connection.self.id).get()
      connection.installationId.assert.isEqualTo(99)
      connection.repositoryFullName.assert.isEqualTo("tolgee/app-renamed")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the list of another organization is neither shown nor changed`() {
    mockGitHub(GitHubRepository(3001, "tolgee/new", 77, "main"))
    val foreignOrganizationId =
      testData.otherOrganizationUserBuilder.defaultOrganizationBuilder.self.id

    performReturn(state()).andIsOk

    availableRepositoryRepository
      .findAllByOrganizationIdAndProvider(foreignOrganizationId, GitProvider.GITHUB)
      .map { it.fullName }
      .assert
      .containsExactly("other/secret")
    performProjectAuthGet(
      "git-integration/github/repositories",
    ).andGetContentAsString.assert.doesNotContain("other/secret")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses a state that was not issued for this user and project`() {
    val states =
      listOf(
        "garbage",
        state(userId = testData.translator.id),
        state(projectId = testData.project.id + 1),
        jwtService.emitTicket(
          testData.user.id,
          JwtService.TicketType.IMG_ACCESS,
          data = stateData(testData.project.id),
        ),
        state(expiresAfter = -60_000),
      )
    states.forEach {
      performReturn(it).andIsBadRequest.andHasErrorMessage(Message.GIT_CONNECT_STATE_INVALID)
    }
    verifyNoInteractions(gitHubProvider)
    list().assert.hasSize(2)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the user's GitHub token is used once and never returned or stored`() {
    mockGitHub(GitHubRepository(3001, "tolgee/new", 77, "main"))

    val response = performReturn(state()).andIsOk.andGetContentAsString

    response.assert.doesNotContain("user-token")
    verify(gitHubProvider, times(1)).exchangeCode("the-code")
    verify(gitHubProvider, times(1)).listPushableRepositories("user-token")
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists the branches of an available repository`() {
    whenever(gitHubProvider.listBranches(GitRepositoryRef(77, "tolgee/app")))
      .doReturn(listOf(GitBranchInfo("main", true), GitBranchInfo("develop", false)))

    performProjectAuthGet(
      "git-integration/available-repositories/$appRepositoryId/branches",
    ).andIsOk.andAssertThatJson {
      node("[0].name").isEqualTo("main")
      node("[0].isProtected").isEqualTo(true)
      node("[1].name").isEqualTo("develop")
      node("[1].isProtected").isEqualTo(false)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `leaves out the branches Tolgee pushes to`() {
    whenever(gitHubProvider.listBranches(GitRepositoryRef(77, "tolgee/app")))
      .doReturn(
        listOf("main", "tolgee/5/main", "tolgee/12/release/1.0", "tolgee/5-2/main", "tolgee/feature", "tolgee-docs")
          .map { GitBranchInfo(it, false) },
      )

    performProjectAuthGet(
      "git-integration/available-repositories/$appRepositoryId/branches",
    ).andIsOk.andAssertThatJson {
      isArray.hasSize(3)
      node("[0].name").isEqualTo("main")
      node("[1].name").isEqualTo("tolgee/feature")
      node("[2].name").isEqualTo("tolgee-docs")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a request for an owner's approval is remembered for the organization`() {
    waiting().assert.isFalse()

    performProjectAuthPost(REQUEST, null).andIsOk

    waiting().assert.isTrue()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a request stops waiting after 7 days`() {
    performProjectAuthPost(REQUEST, null).andIsOk

    setForcedDate(Date(Date().time + 6 * DAY))
    waiting().assert.isTrue()
    setForcedDate(Date(Date().time + 8 * DAY))
    waiting().assert.isFalse()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a return with a repository the organization did not have ends the waiting`() {
    performProjectAuthPost(REQUEST, null).andIsOk
    mockGitHub(GitHubRepository(3001, "tolgee-labs/new", 78, "main"))

    performReturn(state()).andIsOk

    waiting().assert.isFalse()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a return of a known repository under a new installation ends the waiting`() {
    performProjectAuthPost(REQUEST, null).andIsOk
    mockGitHub(GitHubRepository(appRepositoryId, "tolgee/app", 99, "main"))

    performReturn(state()).andIsOk

    waiting().assert.isFalse()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a return with nothing new keeps waiting`() {
    performProjectAuthPost(REQUEST, null).andIsOk
    mockGitHub(GitHubRepository(appRepositoryId, "tolgee/app", 77, "main"))

    performReturn(state()).andIsOk

    waiting().assert.isTrue()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `refuses branches of a repository outside the organization's list`() {
    listOf(9999, testData.foreignAvailableRepository.self.repositoryId).forEach {
      performProjectAuthGet("git-integration/available-repositories/$it/branches")
        .andIsBadRequest
        .andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    }
    verifyNoInteractions(gitHubProvider)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `every endpoint says when GitHub is not configured on the server`() {
    configureGitHubApp(null)
    allRequests().forEach { it().andIsBadRequest.andHasErrorMessage(Message.GIT_PROVIDER_NOT_CONFIGURED) }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `every endpoint needs the feature`() {
    enabledFeaturesProvider.forceEnabled = setOf()
    allRequests().forEach { it().andIsBadRequest.andHasErrorMessage(Message.FEATURE_NOT_ENABLED) }
  }

  @Test
  fun `every endpoint needs the manage permission`() {
    loginAsUser(testData.translator)
    val project = "/v2/projects/${testData.project.id}"
    performAuthGet("$project/git-integration/github/authorize-url").andIsForbidden
    performAuthGet("$project/git-integration/github/install-url").andIsForbidden
    performAuthPost(
      "$project/git-integration/github/return",
      mapOf("code" to "the-code", "state" to "x"),
    ).andIsForbidden
    performAuthGet("$project/git-integration/github/repositories").andIsForbidden
    performAuthGet("$project/$REQUEST").andIsForbidden
    performAuthPost("$project/$REQUEST", null).andIsForbidden
    performAuthGet("$project/git-integration/available-repositories/$appRepositoryId/branches").andIsForbidden
  }

  private fun allRequests() =
    listOf(
      { performProjectAuthGet("git-integration/github/authorize-url") },
      { performProjectAuthGet("git-integration/github/install-url") },
      { performReturn("x") },
      { performProjectAuthGet("git-integration/github/repositories") },
      { performProjectAuthGet(REQUEST) },
      { performProjectAuthPost(REQUEST, null) },
      { performProjectAuthGet("git-integration/available-repositories/$appRepositoryId/branches") },
    )

  private fun waiting(): Boolean {
    var waiting = false
    performProjectAuthGet(REQUEST).andIsOk.andAssertThatJson { node("waiting").isBoolean.satisfies({ waiting = it }) }
    return waiting
  }

  private fun mockGitHub(vararg repositories: GitHubRepository) {
    whenever(gitHubProvider.exchangeCode(any())).doReturn("user-token")
    whenever(gitHubProvider.listPushableRepositories(any())).doReturn(repositories.toList())
  }

  private fun performReturn(state: String) =
    performProjectAuthPost("git-integration/github/return", mapOf("code" to "the-code", "state" to state))

  private fun state(
    userId: Long = testData.user.id,
    projectId: Long = testData.project.id,
    expiresAfter: Long = 60_000,
  ) = jwtService.emitTicket(userId, JwtService.TicketType.GIT_CONNECT, expiresAfter, stateData(projectId))

  private fun stateData(projectId: Long) = mapOf("projectId" to projectId.toString())

  private fun list(): List<GitAvailableRepository> =
    availableRepositoryRepository.findAllByOrganizationIdAndProvider(organizationId, GitProvider.GITHUB)

  private fun getUrl(endpoint: String): String {
    var url = ""
    performProjectAuthGet("git-integration/github/$endpoint").andIsOk.andAssertThatJson {
      node("url").isString.satisfies({ url = it })
    }
    return url
  }

  private fun queryParam(
    url: String,
    name: String,
  ) = UriComponentsBuilder
    .fromUriString(url)
    .build()
    .queryParams
    .getFirst(name)

  private fun configureGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }

  companion object {
    private const val REQUEST = "git-integration/github/installation-request"
    private const val DAY = 24 * 3_600_000L
  }
}
