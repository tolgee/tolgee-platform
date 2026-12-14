package io.tolgee.ee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.constants.Feature
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.ee.component.gitIntegration.GitChangeListener
import io.tolgee.ee.component.gitIntegration.InMemoryGitProvider
import io.tolgee.ee.component.gitIntegration.InMemoryGitProviderConfiguration
import io.tolgee.model.Pat
import io.tolgee.model.UserAccount
import io.tolgee.repository.gitIntegration.GitRepositoryConnectionRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.databind.JsonNode

@Import(InMemoryGitProviderConfiguration::class)
class McpGitToolsTest : AbstractMcpTest() {
  /** Saving the test data is a change too; the listener would mark the branch at a time of its own. */
  @MockitoBean
  lateinit var changeListener: GitChangeListener

  @Autowired
  lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  lateinit var provider: InMemoryGitProvider

  @Autowired
  lateinit var connectionRepository: GitRepositoryConnectionRepository

  lateinit var testData: GitIntegrationTestData
  lateinit var managerPat: Pat
  lateinit var pusherPat: Pat

  private val projectId get() = testData.project.id
  private val connectionId get() = testData.connection.self.id
  private val branchId get() = testData.branchMapping.self.id
  private val ids get() = mapOf("projectId" to projectId, "connectionId" to connectionId, "branchId" to branchId)

  @BeforeEach
  fun setup() {
    testData = GitIntegrationTestData()
    testData.addFeatureBranch()
    testData.addPullRequestStates()
    managerPat = testData.addPat(testData.manager)
    pusherPat = testData.addPat(testData.pusher)
    testDataService.saveTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = setOf(Feature.GIT_INTEGRATION, Feature.BRANCHING)
    configureGitHubApp("set")
    provider.reset()
    provider.seedBranch("tolgee/app", "main", mapOf("README.md" to "readme"))
    provider.seedBranch("tolgee/web", "main", mapOf("README.md" to "readme"))
  }

  @AfterEach
  fun tearDown() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    configureGitHubApp(null)
  }

  @Test
  fun `lists the repositories with the state of their branches in words`() {
    val repositories = call(pusherPat, "list_git_repositories")["repositories"].values()

    val app = repositories.single { it["repository"].asString() == "tolgee/app" }
    assertThat(app["connectionId"].asLong()).isEqualTo(connectionId)
    assertThat(app["path"].asString()).isEqualTo("i18n/en.json")
    assertThat(app["branches"].single()["state"].asString()).isEqualTo("UP_TO_DATE")
    assertThat(stateOf(repositories, "tolgee/repo-1")).isEqualTo("PULL_REQUEST_APPROVED")
    assertThat(stateOf(repositories, "tolgee/repo-2")).isEqualTo("PAUSED")
    assertThat(stateOf(repositories, "tolgee/repo-3")).isEqualTo("PULL_REQUEST_CLOSED")
    assertThat(stateOf(repositories, "tolgee/repo-4")).isEqualTo("PAUSED")
  }

  @Test
  fun `previews and pushes a branch`() {
    val preview = call(pusherPat, "preview_git_push", ids)
    assertThat(preview["files"].values().map { it["path"].asString() }).contains("i18n/en.json")
    val english = preview["files"].values().single { it["path"].asString() == "i18n/en.json" }
    assertThat(english["addedLines"].toString()).contains("Hello")
    assertThat(preview["truncated"].asBoolean()).isFalse()

    val pushed = call(pusherPat, "push_git_branch", ids)

    assertThat(pushed["state"].asString()).isEqualTo("PULL_REQUEST_OPEN")
    assertThat(pushed["pullRequestUrl"].asString()).isNotBlank()
    assertThat(provider.pullRequests).hasSize(1)
    assertThat(call(pusherPat, "preview_git_push", ids)["files"]).isEmpty()
  }

  @Test
  fun `a paused branch is pushed only with the confirmation`() {
    val paused = branchOf("tolgee/repo-4")

    val held = call(pusherPat, "push_git_branch", paused)

    assertThat(held["state"].asString()).isEqualTo("PAUSED")
    assertThat(held["stateDetail"].asString()).contains("confirm=replace")
    assertThat(provider.pushedCommits).isEmpty()
  }

  @Test
  fun `adds a Tolgee branch by its name, changes it and removes it`() {
    val added =
      call(
        managerPat,
        "add_git_branch",
        mapOf(
          "projectId" to projectId,
          "connectionId" to connectionId,
          "tolgeeBranch" to "feature",
          "gitBranch" to "dev",
        ),
      )
    assertThat(added["tolgeeBranch"].asString()).isEqualTo("feature")
    assertThat(added["gitBranch"].asString()).isEqualTo("dev")
    val row = mapOf("projectId" to projectId, "connectionId" to connectionId, "branchId" to added["branchId"].asLong())

    val changed = call(managerPat, "update_git_branch", row + mapOf("gitBranch" to "release", "pushMethod" to "COMMIT"))

    assertThat(changed["gitBranch"].asString()).isEqualTo("release")
    assertThat(changed["pushMethod"].asString()).isEqualTo("COMMIT")
    val changedRow = row + ("branchId" to changed["branchId"].asLong())
    assertThat(call(managerPat, "remove_git_branch", changedRow)["removed"].asBoolean()).isTrue()
    assertToolFails(createMcpClientWithPat(managerPat.token!!), "preview_git_push", changedRow, "resource_not_found")
  }

  @Test
  fun `connects a repository by its name`() {
    val connected =
      call(
        managerPat,
        "connect_git_repository",
        mapOf(
          "projectId" to projectId,
          "repository" to "tolgee/web",
          "path" to "locales/{languageTag}.json",
          "pushSchedule" to "MANUAL",
        ),
      )

    assertThat(connected["repository"].asString()).isEqualTo("tolgee/web")
    assertThat(connected["provider"].asString()).isEqualTo("GITHUB")
    assertThat(connected["pushSchedule"].asString()).isEqualTo("MANUAL")
    assertThat(connected["branches"].single()["gitBranch"].asString()).isEqualTo("main")
    assertToolFails(
      createMcpClientWithPat(managerPat.token!!),
      "connect_git_repository",
      mapOf("projectId" to projectId, "repository" to "tolgee/unknown", "path" to "i18n/en.json"),
      "git_repository_not_allowed",
    )
  }

  @Test
  fun `connecting follows flat JSON files of the repository, unless told otherwise`() {
    provider.seedBranch("tolgee/web", "main", mapOf("locales/en.json" to "{\"cart.items\": \"Items\"}"))
    val arguments =
      mapOf("projectId" to projectId, "repository" to "tolgee/web", "path" to "locales/{languageTag}.json")

    call(managerPat, "connect_git_repository", arguments + ("pushSchedule" to "MANUAL"))

    assertThat(delimiterOf("locales/{languageTag}.json")).isNull()

    call(
      managerPat,
      "connect_git_repository",
      arguments + mapOf("path" to "other/{languageTag}.json", "jsonKeys" to "flat"),
    )

    assertThat(delimiterOf("other/{languageTag}.json")).isNull()
  }

  @Test
  fun `changing branches and connecting needs the permission to manage Git`() {
    val client = createMcpClientWithPat(pusherPat.token!!)

    assertToolFails(
      client,
      "add_git_branch",
      mapOf(
        "projectId" to projectId,
        "connectionId" to connectionId,
        "tolgeeBranch" to "feature",
        "gitBranch" to "dev",
      ),
    )
    assertToolFails(
      client,
      "connect_git_repository",
      mapOf("projectId" to projectId, "repository" to "tolgee/web", "path" to "i18n/en.json"),
    )
    assertToolFails(client, "remove_git_branch", ids)
  }

  @Test
  fun `pushing needs the feature`() {
    enabledFeaturesProvider.forceEnabled = emptySet()

    assertToolFails(createMcpClientWithPat(pusherPat.token!!), "push_git_branch", ids, "feature_not_enabled")
  }

  private fun delimiterOf(template: String): Char? {
    return executeInNewTransaction {
      connectionRepository
        .findAll()
        .single { it.repositoryFullName == "tolgee/web" && it.fileStructureTemplate == template }
        .structureDelimiter
    }
  }

  private fun call(
    pat: Pat,
    tool: String,
    arguments: Map<String, Any?> = mapOf("projectId" to projectId),
  ): JsonNode = callToolAndGetJson(createMcpClientWithPat(pat.token!!), tool, arguments)

  private fun stateOf(
    repositories: Collection<JsonNode>,
    repository: String,
  ): String {
    return repositories.single { it["repository"].asString() == repository }["branches"].single()["state"].asString()
  }

  private fun branchOf(repository: String): Map<String, Any?> {
    val found =
      call(pusherPat, "list_git_repositories")["repositories"].values().single {
        it["repository"].asString() == repository
      }
    return mapOf(
      "projectId" to projectId,
      "connectionId" to found["connectionId"].asLong(),
      "branchId" to found["branches"].single()["branchId"].asLong(),
    )
  }

  private fun GitIntegrationTestData.addPat(owner: UserAccount): Pat {
    lateinit var pat: Pat
    root.data.userAccounts.single { it.self === owner }.build {
      addPat {
        description = "MCP test PAT"
        pat = this
      }
    }
    return pat
  }

  private fun configureGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }
}
