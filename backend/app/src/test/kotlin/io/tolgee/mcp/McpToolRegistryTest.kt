package io.tolgee.mcp

import io.tolgee.AbstractMcpTest
import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.development.testDataBuilder.data.AssistantTestData
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.model.UserAccount
import io.tolgee.security.authentication.TolgeeAuthentication
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

class McpToolRegistryTest : AbstractMcpTest() {
  @Autowired
  lateinit var registry: McpToolRegistry

  private var patData: McpPatTestData? = null

  @AfterEach
  fun cleanPatData() {
    patData?.let { testDataService.cleanTestData(it.testData.root) }
    patData = null
  }

  @Test
  fun `registry lists the tools a PAT client gets from MCP`() {
    val data = createTestDataWithPat().also { patData = it }
    val client = createMcpClientWithPat(data.pat.token!!)

    val mcpNames = client.listTools().tools().map { it.name() }

    registry.registered
      .filterNot { it.assistantOnly }
      .map { it.tool.name() }
      .assert
      .containsExactlyInAnyOrderElementsOf(mcpNames)
  }

  @Test
  fun `assistant-only tools are in the registry but not on the MCP server`() {
    val data = createTestDataWithPat().also { patData = it }
    val client = createMcpClientWithPat(data.pat.token!!)

    registry.registered
      .filter { it.tool.name() in ASSISTANT_ONLY_TOOLS }
      .map { it.assistantOnly }
      .assert
      .isEqualTo(listOf(true, true, true))
    client
      .listTools()
      .tools()
      .map { it.name() }
      .assert
      .doesNotContainAnyElementsOf(ASSISTANT_ONLY_TOOLS)
  }

  @Test
  fun `registry exposes effects`() {
    registry.tools
      .first { it.name == "delete_keys" }
      .destructive.assert
      .isTrue()
    registry.tools
      .first { it.name == "list_projects" }
      .inputSchema["type"]
      .assert
      .isEqualTo("object")
  }

  @Test
  fun `show_projects accepts projects the user can view`() {
    val data = AssistantTestData()
    testDataService.saveTestData(data.root)
    try {
      val result = callAs(data.user, "show_projects", mapOf("projectIds" to listOf(data.project.id, data.projectB.id)))

      result.isError.assert.isFalse()
      result.text.assert.isEqualTo("Shown 2 projects")
    } finally {
      testDataService.cleanTestData(data.root)
    }
  }

  @Test
  fun `show_projects names the projects the user cannot view`() {
    val data = AssistantTestData()
    testDataService.saveTestData(data.root)
    try {
      val result =
        callAs(data.user, "show_projects", mapOf("projectIds" to listOf(data.project.id, data.noAccessProject.id)))

      result.isError.assert.isTrue()
      result.text.assert
        .contains(data.noAccessProject.id.toString())
        .doesNotContain(data.noAccessProject.name)
    } finally {
      testDataService.cleanTestData(data.root)
    }
  }

  private fun callAs(
    user: UserAccount,
    name: String,
    arguments: Map<String, Any?>,
  ): AgentToolResult {
    RequestContextHolder.setRequestAttributes(ServletRequestAttributes(MockHttpServletRequest()))
    SecurityContextHolder.getContext().authentication =
      TolgeeAuthentication(
        credentials = null,
        deviceId = null,
        userAccount = UserAccountDto.fromEntity(user),
        actingAsUserAccount = null,
        isReadOnly = false,
      )
    try {
      return registry.tools.first { it.name == name }.call(arguments)
    } finally {
      SecurityContextHolder.clearContext()
      RequestContextHolder.resetRequestAttributes()
    }
  }

  companion object {
    private val ASSISTANT_ONLY_TOOLS = listOf("show_translations", "find_and_replace", "show_projects")
  }
}
