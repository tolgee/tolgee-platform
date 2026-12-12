package io.tolgee

import io.modelcontextprotocol.client.McpClient
import io.modelcontextprotocol.client.McpSyncClient
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
import io.modelcontextprotocol.spec.McpSchema
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.mcp.McpConstants
import io.tolgee.model.ApiKey
import io.tolgee.model.Pat
import io.tolgee.model.enums.Scope
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.TestInstance
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.test.context.TestPropertySource
import tools.jackson.databind.JsonNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// OSIV is disabled to replicate production MCP environment where tool handlers
// run without an open Hibernate session spanning the request.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestPropertySource(properties = ["spring.jpa.open-in-view=false"])
abstract class AbstractMcpTest : AbstractSpringTest() {
  companion object {
    const val CREDENTIAL_LESS_TOOLS_CALL =
      """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"list_keys","arguments":{}}}"""
    const val MINIMAL_PNG_BASE64 =
      "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAIAAACQd1PeAAAADElEQVR4nGP4z8AAAAMBAQDJ/pLvAAAAAElFTkSuQmCC"
  }

  @LocalServerPort
  protected val port: Int = 0

  private val clients = mutableListOf<McpSyncClient>()

  private val savedTestData = mutableListOf<TestDataBuilder>()

  fun createMcpClientWithPat(pat: String): McpSyncClient =
    createMcpClientWithHeader("tgpat_$pat", McpConstants.DEVELOPER_ENDPOINT_PATH)

  fun createMcpClientWithPak(
    pak: String,
    endpoint: String = McpConstants.DEVELOPER_ENDPOINT_PATH,
  ): McpSyncClient = createMcpClientWithHeader("tgpak_$pak", endpoint)

  fun createMcpClientWithoutAuth(endpoint: String = McpConstants.DEVELOPER_ENDPOINT_PATH): McpSyncClient =
    createMcpClientWithHeader(null, endpoint)

  /** One raw JSON-RPC POST, for tests about what the endpoint answers before any MCP session exists. */
  fun postRawJsonRpc(
    body: String,
    query: String = "",
  ): HttpResponse<String> {
    val request =
      HttpRequest
        .newBuilder(URI.create("http://localhost:$port${McpConstants.DEVELOPER_ENDPOINT_PATH}$query"))
        .header("Content-Type", "application/json")
        .header("Accept", "application/json, text/event-stream")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build()
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
  }

  fun createMcpClientWithBearer(
    accessToken: String,
    endpoint: String = McpConstants.DEVELOPER_ENDPOINT_PATH,
  ): McpSyncClient = createMcpClient(endpoint) { it.header("Authorization", "Bearer $accessToken") }

  private fun createMcpClientWithHeader(
    apiKeyHeader: String?,
    endpoint: String,
  ): McpSyncClient =
    createMcpClient(endpoint) { builder ->
      if (apiKeyHeader != null) {
        builder.header("X-API-Key", apiKeyHeader)
      }
    }

  private fun createMcpClient(
    endpoint: String,
    customizeRequest: (HttpRequest.Builder) -> Unit,
  ): McpSyncClient {
    val transport =
      HttpClientStreamableHttpTransport
        .builder("http://localhost:$port")
        .endpoint(endpoint)
        .httpRequestCustomizer { builder, _, _, _, _ -> customizeRequest(builder) }
        .build()

    val client =
      McpClient
        .sync(transport)
        .clientInfo(McpSchema.Implementation("test-client", "1.0"))
        .requestTimeout(Duration.ofSeconds(10))
        .build()

    client.initialize()
    clients.add(client)
    return client
  }

  @AfterEach
  fun closeMcpClients() {
    clients.forEach {
      try {
        it.close()
      } catch (_: Exception) {
      }
    }
    clients.clear()
  }

  @AfterEach
  fun cleanSavedTestData() {
    savedTestData.forEach { testDataService.cleanTestData(it) }
    savedTestData.clear()
  }

  @AfterEach
  fun clearForcedDateAfterTest() {
    clearForcedDate()
  }

  fun createTestDataWithPat(): McpPatTestData {
    var pat: Pat? = null
    val base = BaseTestData()
    base.userAccountBuilder.build {
      addPat {
        description = "MCP test PAT"
        pat = this
      }
    }
    base.projectBuilder.addBranch {
      name = "main"
      isDefault = true
    }
    testDataService.saveTestData(base.root)
    savedTestData += base.root
    return McpPatTestData(
      testData = base,
      pat = pat!!,
      projectId = base.project.id,
      organizationId = base.projectBuilder.self.organizationOwner.id,
    )
  }

  fun enableNamespaces(projectId: Long) {
    executeInNewTransaction {
      val project = projectService.get(projectId)
      project.useNamespaces = true
      projectService.save(project)
    }
  }

  fun createTestDataWithPak(
    scopes: Set<Scope> = Scope.projectAssignable,
    pakKey: String = "test_pak_key",
    base: BaseTestData = BaseTestData(userName = "pak_test_user", projectName = "pak_test_project"),
  ): McpPakTestData {
    var apiKey: ApiKey? = null
    base.projectBuilder.build {
      addApiKey {
        key = pakKey
        scopesEnum = scopes.toMutableSet()
        userAccount = base.userAccountBuilder.self
        apiKey = this
      }
    }
    base.projectBuilder.addBranch {
      name = "main"
      isDefault = true
    }
    testDataService.saveTestData(base.root)
    savedTestData += base.root
    return McpPakTestData(
      testData = base,
      apiKey = apiKey!!,
      projectId = base.project.id,
      organizationId = base.projectBuilder.self.organizationOwner.id,
      userAccountId = base.userAccountBuilder.self.id,
    )
  }

  /** Also fails the test when a call errors without a Tolgee code: the SDK answers so when a result breaks its schema. */
  fun callTool(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
  ): McpSchema.CallToolResult {
    val result = client.callTool(McpSchema.CallToolRequest(name, arguments))
    if (result.isError == true) {
      assertThat((result.content().first() as McpSchema.TextContent).text())
        .describedAs("$name failed without a Tolgee error code: does its result match its output schema?")
        .startsWith("{\"code\":")
    }
    return result
  }

  fun callToolAndGetJson(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
  ): JsonNode {
    val result = callTool(client, name, arguments)
    val textContent = result.content().first() as McpSchema.TextContent
    return objectMapper.readTree(textContent.text())
  }

  fun assertToolSucceeds(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
  ) {
    val result = callTool(client, name, arguments)
    assertThat(result.isError).isFalse()
  }

  fun callToolAndGetError(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
  ): JsonNode = objectMapper.readTree(callToolAndGetErrorText(client, name, arguments))

  fun callToolAndGetErrorText(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
  ): String {
    val result = callTool(client, name, arguments)
    assertThat(result.isError).describedAs("$name should fail").isTrue()
    return (result.content().first() as McpSchema.TextContent).text()
  }

  fun assertToolFails(
    client: McpSyncClient,
    name: String,
    arguments: Map<String, Any?> = emptyMap(),
    expectedError: String = "operation_not_permitted",
  ) {
    assertThat(callToolAndGetErrorText(client, name, arguments)).contains(expectedError)
  }

  fun uploadImage(client: McpSyncClient): Long =
    callToolAndGetJson(client, "upload_image", mapOf("image" to MINIMAL_PNG_BASE64))["uploadedImageId"].asLong()

  fun expectToolFailure(block: () -> McpSchema.CallToolResult) {
    assertThat(block().isError).isTrue()
  }

  data class McpPatTestData(
    val testData: BaseTestData,
    val pat: Pat,
    val projectId: Long,
    val organizationId: Long,
  )

  data class McpPakTestData(
    val testData: BaseTestData,
    val apiKey: ApiKey,
    val projectId: Long,
    val organizationId: Long,
    val userAccountId: Long,
  )
}
