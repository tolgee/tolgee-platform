package io.tolgee.ee.api.v2.controllers.gitIntegration

import io.tolgee.ProjectAuthControllerTest
import io.tolgee.component.SchedulingManager
import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitBranchInfo
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.GitLabProvider
import io.tolgee.ee.component.gitIntegration.GitLabRepository
import io.tolgee.ee.component.gitIntegration.GitLabTokenInfo
import io.tolgee.ee.component.gitIntegration.GitProviderException
import io.tolgee.ee.component.gitIntegration.GitRepositoryRef
import io.tolgee.ee.component.gitIntegration.GitTokenAccess
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.gitIntegration.GitProvider
import io.tolgee.model.gitIntegration.GitPushSchedule
import io.tolgee.repository.gitIntegration.GitAccessTokenRepository
import io.tolgee.repository.gitIntegration.GitBranchMappingRepository
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import io.tolgee.testing.annotations.ProjectJWTAuthTestMethod
import io.tolgee.testing.assert
import io.tolgee.util.executeInNewTransaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.ResultActions
import java.util.Date

@Import(InMemoryGitProviderConfiguration::class)
class GitLabConnectControllerTest : ProjectAuthControllerTest("/v2/projects/") {
  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var accessTokenRepository: GitAccessTokenRepository

  @Autowired
  private lateinit var connectionRepository: GitRepositoryConnectionRepository

  @Autowired
  private lateinit var branchMappingRepository: GitBranchMappingRepository

  @Autowired
  private lateinit var provider: InMemoryGitProvider

  @MockitoBean
  @Autowired
  private lateinit var gitLabProvider: GitLabProvider

  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  private lateinit var changeListener: GitChangeListener

  lateinit var testData: GitIntegrationTestData

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    projectSupplier = { testData.projectBuilder.self }
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION)
    Mockito.reset(gitLabProvider)
    whenever(gitLabProvider.listPushableRepositories(any())).doReturn(listOf(APP, WEB))
    provider.reset()
    provider.seedBranch(APP.fullName, "main", mapOf("README.md" to "readme"))
    // A connected branch is due at once; the real checker must not push it behind the test's back.
    SchedulingManager.cancelAll()
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `keeps a token GitLab accepts and never returns it`() {
    save()
    val access = GitTokenAccess("https://gitlab.com", "glpat-new")
    whenever(gitLabProvider.readToken(access)).doReturn(GitLabTokenInfo("tolgee-bot", Date(1_804_809_600_000)))

    addToken("  glpat-new ").andIsOk.andAssertThatJson {
      node("id").isNumber
      node("name").isEqualTo("tolgee-bot")
      node("expiresAt").isEqualTo(1_804_809_600_000)
      node("url").isEqualTo("https://gitlab.com")
      node("token").isAbsent()
    }

    val stored = tokens().single()
    stored.token.assert.isEqualTo("glpat-new")
    stored.provider.assert.isEqualTo(GitProvider.GITLAB)
    stored.expiresAt!!
      .time.assert
      .isEqualTo(1_804_809_600_000)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `keeps the address of a self-managed GitLab without the slash at its end`() {
    save()
    whenever(gitLabProvider.readToken(GitTokenAccess("https://gitlab.example.com/git", "glpat-new")))
      .doReturn(GitLabTokenInfo("bot", null))

    addToken("glpat-new", url = "https://gitlab.example.com/git/").andIsOk.andAssertThatJson {
      node("url").isEqualTo("https://gitlab.example.com/git")
      node("expiresAt").isNull()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a token GitLab rejects is not kept`() {
    save()
    whenever(gitLabProvider.readToken(any()))
      .doThrow(GitProviderException(Message.GIT_ACCESS_TOKEN_REJECTED, "401 Unauthorized"))

    addToken("glpat-wrong").andIsBadRequest.andHasErrorMessage(Message.GIT_ACCESS_TOKEN_REJECTED)

    tokens().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `an address that is not a plain https address is refused before anything is sent to it`() {
    save()
    listOf(
      "http://gitlab.example.com",
      "https://user:pass@gitlab.example.com",
      "gitlab.example.com",
      "https://",
    ).forEach {
      addToken("glpat-new", url = it).andIsBadRequest.andHasErrorMessage(Message.URL_NOT_VALID)
    }

    verifyNoInteractions(gitLabProvider)
    tokens().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `offers what the stored tokens can push to`() {
    val token = testData.addGitLabToken().self
    save()

    performProjectAuthGet("git-integration/gitlab/repositories").andIsOk.andAssertThatJson {
      node("").isArray.hasSize(2)
      node("[0].id").isEqualTo(APP.id)
      node("[0].fullName").isEqualTo(APP.fullName)
      node("[0].defaultBranch").isEqualTo("main")
      node("[0].accessTokenId").isEqualTo(token.id)
      node("[1].fullName").isEqualTo(WEB.fullName)
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a token that stopped working offers nothing and breaks nothing`() {
    testData.addGitLabToken()
    save()
    whenever(gitLabProvider.listPushableRepositories(any()))
      .doThrow(GitProviderException(Message.GIT_PROVIDER_ACCESS_LOST, null))

    performProjectAuthGet("git-integration/gitlab/repositories").andIsOk.andAssertThatJson {
      node("").isArray.isEmpty()
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `lists the branches of a GitLab repository without Tolgee's own`() {
    val token = testData.addGitLabToken().self
    save()
    val access = GitTokenAccess(token.baseUrl, token.token)
    val repo = GitRepositoryRef(0, APP.fullName, GitProvider.GITLAB, access, APP.id)
    whenever(gitLabProvider.listBranches(repo))
      .doReturn(listOf(GitBranchInfo("main", true), GitBranchInfo("tolgee/1/main", false)))

    performProjectAuthGet("$AVAILABLE/${APP.id}/branches?provider=GITLAB&accessTokenId=${token.id}")
      .andIsOk
      .andAssertThatJson {
        node("").isArray.hasSize(1)
        node("[0].name").isEqualTo("main")
        node("[0].isProtected").isEqualTo(true)
      }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `connects a GitLab repository and pushes to it with its token`() {
    val token = testData.addGitLabToken().self
    save()
    var id = 0L
    var branchId = 0L

    connect(token.id).andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
      node("provider").isEqualTo("GITLAB")
      node("accessToken.id").isEqualTo(token.id)
      node("accessToken.name").isEqualTo("tolgee-bot")
      node("accessToken.token").isAbsent()
      node("repositoryFullName").isEqualTo(APP.fullName)
      node("branches[0].id").isNumber.satisfies({ branchId = it.toLong() })
    }
    performProjectAuthPost("git-repositories/$id/branches/$branchId/push", null).andIsOk.andAssertThatJson {
      node("lastError").isNull()
      node("pullRequestNumber").isNumber
    }

    provider.pullRequests
      .single()
      .repository.assert
      .isEqualTo(APP.fullName)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a commit of a GitLab repository links to its GitLab`() {
    val token = testData.addGitLabToken().self
    save()
    var id = 0L
    var branchId = 0L

    connect(token.id, pushMethod = "COMMIT").andIsOk.andAssertThatJson {
      node("id").isNumber.satisfies({ id = it.toLong() })
      node("branches[0].id").isNumber.satisfies({ branchId = it.toLong() })
    }
    performProjectAuthPost("git-repositories/$id/branches/$branchId/push", null).andIsOk.andAssertThatJson {
      node("commitUrl").asString().startsWith("https://gitlab.com/tolgee/gitlab-app/-/commit/")
    }
    performProjectAuthGet("git-repositories").andIsOk.andAssertThatJson {
      node("_embedded.gitRepositoryConnections[1].branches[0].commitUrl")
        .asString()
        .startsWith("https://gitlab.com/tolgee/gitlab-app/-/commit/")
    }
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a repository is not connected without a token of the project that reaches it`() {
    val token = testData.addGitLabToken().self
    val foreign = testData.addGitLabTokenOfOtherProject().self
    save()

    connect(foreign.id).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    connect(null).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)
    connect(token.id, repositoryId = 999).andIsBadRequest.andHasErrorMessage(Message.GIT_REPOSITORY_NOT_ALLOWED)

    connectionRepository.findAllByProjectId(testData.project.id).assert.hasSize(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the token goes with the last repository that uses it`() {
    val token = testData.addGitLabToken().self
    save()
    val first = connectedId(connect(token.id))
    val second = connectedId(connect(token.id, repositoryId = WEB.id))

    performProjectAuthDelete("git-repositories/$first").andIsOk
    tokens().assert.hasSize(1)

    performProjectAuthDelete("git-repositories/$second").andIsOk
    tokens().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `disconnecting a repository keeps a token that was just entered for another one`() {
    val used = testData.addGitLabToken().self
    val justEntered = testData.addSelfManagedGitLabToken().self
    save()
    val connected = connectedId(connect(used.id))

    performProjectAuthDelete("git-repositories/$connected").andIsOk

    tokens().map { it.id }.assert.containsExactly(justEntered.id)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `the same project id at two GitLabs is two repositories`() {
    val cloud = testData.addGitLabToken().self
    val selfManaged = testData.addSelfManagedGitLabToken().self
    save()

    connect(cloud.id).andIsOk
    connect(selfManaged.id).andIsOk
    connect(selfManaged.id).andIsBadRequest.andHasErrorMessage(Message.GIT_FILES_ALREADY_CONNECTED)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a repository the cut list does not hold is asked for alone`() {
    val token = testData.addGitLabToken().self
    save()
    whenever(gitLabProvider.listPushableRepositories(any())).doReturn(listOf(WEB))
    whenever(gitLabProvider.findPushableRepository(any(), eq(APP.id))).doReturn(APP)

    connect(token.id).andIsOk
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a changed token is used for its repositories, and their failing branches are tried again`() {
    testData.setGitLab()
    testData.setSchedule(GitPushSchedule.QUIET)
    testData.setFailing()
    save()
    val token = testData.connection.self.accessToken!!
    whenever(gitLabProvider.readToken(GitTokenAccess("https://gitlab.com", "glpat-fresh")))
      .doReturn(GitLabTokenInfo("fresh-bot", Date(1_804_809_600_000)))
    val before = Date()

    changeToken(token.id, "glpat-fresh").andIsOk.andAssertThatJson {
      node("id").isEqualTo(token.id)
      node("name").isEqualTo("fresh-bot")
      node("expiresAt").isEqualTo(1_804_809_600_000)
      node("token").isAbsent()
    }

    tokens()
      .single()
      .token.assert
      .isEqualTo("glpat-fresh")
    branchMappingRepository
      .findById(testData.branchMapping.self.id)
      .get()
      .nextPushAt!!
      .assert
      .isAfterOrEqualTo(Date(before.time - 1000))
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a new token GitLab rejects does not replace the old one`() {
    val token = testData.addGitLabToken().self
    save()
    whenever(gitLabProvider.readToken(any()))
      .doThrow(GitProviderException(Message.GIT_ACCESS_TOKEN_REJECTED, null))

    changeToken(token.id, "glpat-wrong").andIsBadRequest.andHasErrorMessage(Message.GIT_ACCESS_TOKEN_REJECTED)

    tokens()
      .single()
      .token.assert
      .isEqualTo(GitIntegrationTestData.GITLAB_TOKEN)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a token of another project cannot be changed`() {
    val foreign = testData.addGitLabTokenOfOtherProject().self
    save()

    changeToken(foreign.id, "glpat-fresh").andIsNotFound

    verifyNoInteractions(gitLabProvider)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a project that moves to another organization keeps its GitLab repository and loses its GitHub one`() {
    val token = testData.addGitLabToken().self
    save()
    val gitLab = connectedId(connect(token.id))
    val otherOrganizationId = testData.otherOrganizationUserBuilder.defaultOrganizationBuilder.self.id

    executeInNewTransaction(platformTransactionManager) {
      projectService.transferToOrganization(testData.project.id, otherOrganizationId)
    }

    connectionRepository
      .findAllByProjectId(testData.project.id)
      .map { it.id }
      .assert
      .containsExactly(gitLab)
    tokens().assert.hasSize(1)
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `a token no repository used for a day is forgotten`() {
    testData.addGitLabToken()
    save()

    setForcedDate(Date(Date().time + 23 * HOUR))
    performProjectAuthGet("git-integration/gitlab/repositories").andIsOk
    tokens().assert.hasSize(1)

    setForcedDate(Date(Date().time + 25 * HOUR))
    performProjectAuthGet("git-integration/gitlab/repositories").andIsOk.andAssertThatJson {
      node("").isArray.isEmpty()
    }
    tokens().assert.isEmpty()
  }

  @Test
  @ProjectJWTAuthTestMethod
  fun `GitLab needs the feature`() {
    save()
    enabledFeaturesProvider.forceEnabled = emptySet()

    addToken("glpat-new").andIsBadRequest
    performProjectAuthGet("git-integration/gitlab/repositories").andIsBadRequest
  }

  @Test
  fun `GitLab needs the manage permission`() {
    save()
    loginAsUser(testData.translator)
    val project = "/v2/projects/${testData.project.id}"

    performAuthPost("$project/git-integration/gitlab/tokens", mapOf("token" to "glpat-new")).andIsForbidden
    performAuthGet("$project/git-integration/gitlab/repositories").andIsForbidden
    performAuthPut("$project/git-integration/gitlab/tokens/1", mapOf("token" to "glpat-new")).andIsForbidden
  }

  private fun save() {
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
  }

  private fun tokens() =
    accessTokenRepository.findAllByProjectIdAndProviderOrderByIdDesc(testData.project.id, GitProvider.GITLAB)

  private fun addToken(
    token: String,
    url: String? = null,
  ) = performProjectAuthPost("git-integration/gitlab/tokens", mapOf("token" to token, "url" to url))

  private fun changeToken(
    id: Long,
    token: String,
  ) = performProjectAuthPut("git-integration/gitlab/tokens/$id", mapOf("token" to token))

  private fun connect(
    accessTokenId: Long?,
    repositoryId: Long = APP.id,
    pushMethod: String = "PULL_REQUEST",
  ): ResultActions {
    val request =
      mapOf(
        "provider" to "GITLAB",
        "accessTokenId" to accessTokenId,
        "repositoryId" to repositoryId,
        "gitBranch" to "main",
        "pushMethod" to pushMethod,
        "path" to "locales/{languageTag}.json",
        "format" to "JSON",
        "commitMessage" to "chore: translations",
      )
    return performProjectAuthPost("git-repositories", request)
  }

  private fun connectedId(result: ResultActions): Long {
    var id = 0L
    result.andIsOk.andAssertThatJson { node("id").isNumber.satisfies({ id = it.toLong() }) }
    return id
  }

  companion object {
    private const val AVAILABLE = "git-integration/available-repositories"
    private const val HOUR = 3_600_000L
    private val APP = GitLabRepository(501, "tolgee/gitlab-app", "main")
    private val WEB = GitLabRepository(502, "tolgee/gitlab-web", "main")
  }
}
