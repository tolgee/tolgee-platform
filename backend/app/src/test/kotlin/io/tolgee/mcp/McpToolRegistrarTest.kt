package io.tolgee.mcp

import io.modelcontextprotocol.server.McpServer
import io.modelcontextprotocol.server.McpStatelessSyncServer
import io.modelcontextprotocol.spec.McpSchema
import io.swagger.v3.oas.annotations.media.Schema
import io.tolgee.exceptions.OutOfCreditsException
import io.tolgee.exceptions.OutOfCreditsException.Reason
import io.tolgee.mcp.tools.McpToolEffect
import io.tolgee.mcp.tools.McpToolRegistrar
import io.tolgee.mcp.tools.toolSchema
import io.tolgee.model.enums.Scope
import io.tolgee.security.authentication.AuthTokenType
import io.tolgee.security.oauth2.OAuth2Audience
import io.tolgee.testing.assertions.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport
import tools.jackson.databind.ObjectMapper

class McpToolRegistrarTest {
  private val servers = mutableListOf<McpStatelessSyncServer>()

  @AfterEach
  fun closeServers() {
    servers.forEach { it.close() }
  }

  @Test
  fun `the full server gets every tool`() {
    val names = registeredToolNames(oauthOnly = false)

    assertThat(names).isEqualTo(setOf("any_token", "pat_only", "pat_only_opted_in", "org_scope"))
  }

  @Test
  fun `the OAuth server gets only tools an OAuth token can run`() {
    val names = registeredToolNames(oauthOnly = true)

    assertThat(names).isEqualTo(setOf("any_token", "pat_only_opted_in"))
  }

  @Test
  fun `every endpoint has an OAuth audience of its own`() {
    val audiences = McpEndpoint.entries.map { OAuth2Audience.forRequestPath(it.path) }

    assertThat(audiences).doesNotContain(OAuth2Audience.API).doesNotHaveDuplicates()
  }

  @Test
  fun `running out of credits is reported with its Tolgee code`() {
    val result = registrar(oauthOnly = false).toErrorResult(OutOfCreditsException(Reason.OUT_OF_CREDITS))

    assertThat(result.text()).isEqualTo("""{"code":"out_of_credits"}""")
  }

  @Test
  fun `an unexpected exception is reported without its message`() {
    val result = registrar(oauthOnly = false).toErrorResult(IllegalStateException("secret detail"))

    assertThat(result.isError).isTrue()
    assertThat(result.text()).isEqualTo("""{"code":"unexpected_error_occurred"}""")
  }

  private fun McpSchema.CallToolResult.text() = (content().single() as McpSchema.TextContent).text()

  private fun registeredToolNames(oauthOnly: Boolean): Set<String> {
    val registrar = registrar(oauthOnly)

    registrar.addTestTool("any_token", spec(AuthTokenType.ANY))
    registrar.addTestTool("pat_only", spec(AuthTokenType.ONLY_PAT))
    registrar.addTestTool("pat_only_opted_in", spec(AuthTokenType.ONLY_PAT).copy(allowsOAuthToken = true))
    registrar.addTestTool("org_scope", spec(AuthTokenType.ANY, arrayOf(Scope.ORGANIZATION_MEMBERS_MANAGE)))

    return servers
      .last()
      .listTools()
      .map { it.name() }
      .toSet()
  }

  private fun registrar(oauthOnly: Boolean): McpToolRegistrar {
    val server =
      McpServer
        .sync(WebMvcStatelessServerTransport.builder().build())
        .capabilities(
          McpSchema.ServerCapabilities
            .builder()
            .tools(false)
            .build(),
        ).build()
    servers += server
    return McpToolRegistrar(server, oauthOnly, McpEndpoint.DEVELOPER, ObjectMapper())
  }

  private fun McpToolRegistrar.addTestTool(
    name: String,
    spec: ToolEndpointSpec,
  ) {
    addTool(name, name, McpToolEffect.READ_ONLY, name, toolSchema {}, spec) { Done(true) }
  }

  private fun spec(
    allowedTokenType: AuthTokenType,
    requiredOrgScopes: Array<Scope>? = null,
  ) = ToolEndpointSpec(
    mcpOperation = "test_op",
    requiredScopes = null,
    allowedTokenType = allowedTokenType,
    isWriteOperation = false,
    requiredOrgScopes = requiredOrgScopes,
  )

  data class Done(
    @Schema(description = "Always true") val done: Boolean,
  )
}
