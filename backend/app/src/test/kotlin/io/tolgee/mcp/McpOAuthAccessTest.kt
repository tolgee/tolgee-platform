package io.tolgee.mcp

import io.modelcontextprotocol.client.McpSyncClient
import io.tolgee.AbstractMcpTest
import io.tolgee.component.KeyGenerator
import io.tolgee.development.testDataBuilder.data.McpOAuthTestData
import io.tolgee.fixtures.OAuth2TestTokens
import io.tolgee.model.enums.Scope
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.security.oauth2.OAuth2Audience
import io.tolgee.testing.assert
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/**
 * The MCP endpoint is the reason this authorization server exists, and it is a RouterFunction: the servlet
 * interceptors never run for it, so its OAuth enforcement is a parallel implementation in [McpRequestContext].
 * These cases drive a real bearer token over HTTP through that path rather than mocking the facade.
 */
class McpOAuthAccessTest : AbstractMcpTest() {
  @Autowired
  private lateinit var oauth2GrantRepository: OAuth2GrantRepository

  @Autowired
  private lateinit var keyGenerator: KeyGenerator

  private lateinit var oauth2Tokens: OAuth2TestTokens
  private lateinit var testData: McpOAuthTestData

  @BeforeEach
  fun setup() {
    oauth2Tokens = OAuth2TestTokens(oauth2GrantRepository, userAccountService, keyGenerator)
    testData = McpOAuthTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    oauth2Tokens.deleteAll()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a project-scoped tool succeeds for a token holding the project and the scope`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value), testData.project.id)

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "list_keys", projectArgument())

    assertThat(result["items"]).isNotNull
  }

  @Test
  fun `a project-scoped tool is refused for a token bound to another project`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value), testData.otherProject.id)

    assertToolFails(
      createMcpClientWithBearer(token),
      "list_keys",
      projectArgument(),
      expectedError = "user_has_no_project_access",
    )
  }

  @Test
  fun `a project-scoped tool is refused for a token that does not carry the scope`() {
    // activity.view implies no key or translation scope; translations.view would expand to keys.view and pass.
    val token = tokenFor(listOf(Scope.ACTIVITY_VIEW.value), testData.project.id)

    assertToolFails(createMcpClientWithBearer(token), "list_keys", projectArgument())
  }

  @Test
  fun `an OAuth client is offered every tool a personal access token client is`() {
    val token = tokenFor(Scope.projectAssignable.map { it.value }, null)
    val patData = createTestDataWithPat()
    try {
      val patToolNames = listedToolNames(createMcpClientWithPat(patData.pat.token!!)).toSet()
      val oauthToolNames = listedToolNames(createMcpClientWithBearer(token)).toSet()

      assertThat(oauthToolNames).contains("create_project")
      assertThat(patToolNames - oauthToolNames).isEmpty()
    } finally {
      testDataService.cleanTestData(patData.testData.root)
    }
  }

  @Test
  fun `create_project creates a project for an all-projects token holding the organization scope`() {
    val token = tokenFor(listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value), null)

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "create_project", newProjectIn(ownOrganizationId))

    val created = projectService.get(result["id"].asLong())
    assertThat(created.name).isEqualTo("OAuth project")
    assertThat(created.organizationOwner.id).isEqualTo(ownOrganizationId)
    projectService.deleteProject(created.id)
  }

  @Test
  fun `create_project is refused for a token bound to one project`() {
    val token = tokenFor(listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value), testData.project.id)

    assertCreateProjectRefused(token, ownOrganizationId, "oauth_access_not_allowed")
  }

  @Test
  fun `create_project is refused for a token without the organization scope`() {
    val token = tokenFor(Scope.projectAssignable.map { it.value }, null)

    assertCreateProjectRefused(token, ownOrganizationId, "oauth_access_not_allowed")
  }

  @Test
  fun `create_project is refused in an organization where the user is only a member`() {
    val token = tokenFor(listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value), null)

    assertCreateProjectRefused(
      token,
      testData.memberOrganization.id,
      "user_is_not_owner_or_maintainer_of_organization",
    )
  }

  @Test
  fun `create_project is refused for a server admin who is no member of the organization`() {
    val token =
      oauth2Tokens.issue(
        subject = testData.admin.id,
        scopes = listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value),
        projectIds = null,
        audience = OAuth2Audience.MCP,
      )

    assertCreateProjectRefused(token, ownOrganizationId, "user_is_not_owner_or_maintainer_of_organization")
  }

  @Test
  fun `a personal access token client is offered create_project`() {
    val patData = createTestDataWithPat()
    try {
      assertThat(listedToolNames(createMcpClientWithPat(patData.pat.token!!))).contains("create_project")
    } finally {
      testDataService.cleanTestData(patData.testData.root)
    }
  }

  @Test
  fun `list_projects returns only the project a token is bound to`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value), testData.project.id)

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "list_projects")

    assertThat(listedProjectIds(result)).isEqualTo(listOf(testData.project.id))
  }

  @Test
  fun `list_projects returns every project the user can reach for an all-projects token`() {
    val token =
      oauth2Tokens.issue(
        subject = testData.user.id,
        scopes = listOf(Scope.KEYS_VIEW.value),
        projectIds = null,
        audience = OAuth2Audience.MCP,
      )

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "list_projects")

    assertThat(listedProjectIds(result).containsAll(listOf(testData.project.id, testData.otherProject.id))).isTrue()
  }

  @Test
  fun `a revoked token no longer authenticates`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value), testData.project.id)
    oauth2Tokens.revoke(token)

    val response = mcpInitializeWith(token)

    response.statusCode().assert.isEqualTo(401)
    response
      .headers()
      .firstValue("WWW-Authenticate")
      .orElse("")
      .assert
      .contains("invalid_token")
  }

  @Test
  fun `a token bound to one project needs no explicit projectId`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value), testData.project.id)

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "list_keys")

    assertThat(result["items"]).isNotNull
  }

  @Test
  fun `an all-projects token has no implicit project to fall back on`() {
    val token =
      oauth2Tokens.issue(
        subject = testData.user.id,
        scopes = listOf(Scope.KEYS_VIEW.value),
        projectIds = null,
        audience = OAuth2Audience.MCP,
      )

    assertToolFails(createMcpClientWithBearer(token), "list_keys", expectedError = "project_not_selected")
  }

  @Test
  fun `an API-audience token is refused by the MCP endpoint with invalid_token`() {
    val token =
      oauth2Tokens.issue(
        subject = testData.user.id,
        scopes = listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value),
        projectIds = listOf(testData.project.id),
        audience = OAuth2Audience.API,
      )

    val response = mcpInitializeWith(token)

    response.statusCode().assert.isEqualTo(401)
    response
      .headers()
      .firstValue("WWW-Authenticate")
      .orElse("")
      .assert
      .contains("invalid_token")
  }

  @Test
  fun `a developer-audience token is refused by the linguist endpoint with invalid_token`() {
    val response = mcpInitializeWith(tokenFor(listOf(Scope.KEYS_VIEW.value), null), McpConstants.LINGUIST_ENDPOINT_PATH)

    response.statusCode().assert.isEqualTo(401)
    response
      .headers()
      .firstValue("WWW-Authenticate")
      .orElse("")
      .assert
      .contains("invalid_token")
      .contains("/.well-known/oauth-protected-resource/mcp/linguist")
  }

  @Test
  fun `a linguist-audience token is offered the linguist tools and refused by the developer endpoint`() {
    val token =
      oauth2Tokens.issue(
        subject = testData.user.id,
        scopes = Scope.entries.map { it.value },
        projectIds = listOf(testData.project.id),
        audience = OAuth2Audience.MCP_LINGUIST,
      )

    mcpInitializeWith(token).statusCode().assert.isEqualTo(401)

    val names = listedToolNames(createMcpClientWithBearer(token, McpConstants.LINGUIST_ENDPOINT_PATH))
    assertThat(names).contains("set_translation_state", "get_translations")
    assertThat(names).doesNotContain("create_keys")
  }

  @Test
  fun `the token that created a project can go on to set it up`() {
    val token = tokenFor(listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value, Scope.LANGUAGES_EDIT.value), null)
    val client = createMcpClientWithBearer(token)
    val projectId = callToolAndGetJson(client, "create_project", newProjectIn(ownOrganizationId))["id"].asLong()

    callToolAndGetJson(client, "create_language", mapOf("projectId" to projectId, "name" to "German", "tag" to "de"))

    assertThat(languageService.findAll(projectId).map { it.tag }).contains("de")
    projectService.deleteProject(projectId)
  }

  @Test
  fun `a token bound to an organization creates a project there and can go on to set it up`() {
    val token =
      tokenFor(
        listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value, Scope.LANGUAGES_EDIT.value),
        null,
        organizationId = ownOrganizationId,
      )
    val client = createMcpClientWithBearer(token)
    val projectId = callToolAndGetJson(client, "create_project", newProjectIn(ownOrganizationId))["id"].asLong()

    callToolAndGetJson(client, "create_language", mapOf("projectId" to projectId, "name" to "German", "tag" to "de"))

    assertThat(languageService.findAll(projectId).map { it.tag }).contains("de")
    projectService.deleteProject(projectId)
  }

  @Test
  fun `create_project is refused in an organization other than the one the token is bound to`() {
    val token =
      tokenFor(
        listOf(Scope.ORGANIZATION_PROJECTS_CREATE.value),
        null,
        organizationId = testData.memberOrganization.id,
      )

    assertCreateProjectRefused(token, ownOrganizationId, "oauth_access_not_allowed")
  }

  @Test
  fun `an all-projects token bound to another organization neither reads, writes nor lists the project`() {
    val token =
      tokenFor(
        listOf(Scope.KEYS_VIEW.value, Scope.TRANSLATIONS_VIEW.value, Scope.LANGUAGES_EDIT.value),
        null,
        organizationId = testData.memberOrganization.id,
      )
    val client = createMcpClientWithBearer(token)

    assertToolFails(client, "list_keys", projectArgument(), expectedError = "user_has_no_project_access")
    assertToolFails(
      client,
      "create_language",
      mapOf("projectId" to testData.project.id, "name" to "German", "tag" to "de"),
      expectedError = "user_has_no_project_access",
    )
    assertThat(listedProjectIds(callToolAndGetJson(client, "list_projects"))).isEmpty()
  }

  @Test
  fun `list_projects returns the projects of the organization a token is bound to`() {
    val token = tokenFor(listOf(Scope.KEYS_VIEW.value), null, organizationId = ownOrganizationId)

    val result = callToolAndGetJson(createMcpClientWithBearer(token), "list_projects")

    assertThat(listedProjectIds(result)).containsExactlyInAnyOrder(testData.project.id, testData.otherProject.id)
  }

  private val ownOrganizationId get() = testData.project.organizationOwner.id

  private fun newProjectIn(organizationId: Long) =
    mapOf(
      "name" to "OAuth project",
      "organizationId" to organizationId,
      "languages" to listOf(mapOf("name" to "English", "tag" to "en")),
    )

  private fun assertCreateProjectRefused(
    token: String,
    organizationId: Long,
    expectedError: String,
  ) {
    assertToolFails(createMcpClientWithBearer(token), "create_project", newProjectIn(organizationId), expectedError)
    assertThat(projectService.findAllInOrganization(organizationId).map { it.name }).doesNotContain("OAuth project")
  }

  private fun listedProjectIds(result: JsonNode): List<Long> {
    val items = result["items"]
    return (0 until items.size()).map { items[it]["id"].asLong() }
  }

  private fun projectArgument() = mapOf("projectId" to testData.project.id)

  private fun mcpInitializeWith(
    token: String,
    path: String = McpConstants.DEVELOPER_ENDPOINT_PATH,
  ): HttpResponse<String> {
    val body =
      """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",""" +
        """"capabilities":{},"clientInfo":{"name":"test-client","version":"1.0"}}}"""
    val request =
      HttpRequest
        .newBuilder(URI.create("http://localhost:$port$path"))
        .header("Authorization", "Bearer $token")
        .header("Content-Type", "application/json")
        .header("Accept", "application/json, text/event-stream")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build()
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
  }

  private fun listedToolNames(client: McpSyncClient): List<String> = client.listTools().tools().map { it.name() }

  private fun tokenFor(
    scopes: List<String>,
    projectId: Long?,
    organizationId: Long? = null,
  ): String =
    oauth2Tokens.issue(
      subject = testData.user.id,
      scopes = scopes,
      projectIds = projectId?.let { listOf(it) },
      audience = OAuth2Audience.MCP,
      organizationId = organizationId,
    )
}
