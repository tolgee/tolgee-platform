package io.tolgee.mcp

import io.modelcontextprotocol.spec.McpSchema
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.tolgee.component.agentTools.AgentTool
import io.tolgee.component.agentTools.AgentToolRegistry
import io.tolgee.component.agentTools.AgentToolResult
import io.tolgee.mcp.tools.McpToolEffect
import io.tolgee.mcp.tools.McpToolRegistrar
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

class RegisteredMcpTool(
  val tool: McpSchema.Tool,
  val effect: McpToolEffect,
  val spec: ToolEndpointSpec,
  val handler: (McpSchema.CallToolRequest) -> CallToolResult,
  val assistantOnly: Boolean = false,
)

@Component
class McpToolRegistry(
  toolsProviders: List<McpToolsProvider>,
  private val objectMapper: ObjectMapper,
) : AgentToolRegistry {
  val registered: List<RegisteredMcpTool> =
    McpToolRegistrar().also { registrar -> toolsProviders.forEach { it.register(registrar) } }.tools

  override val tools: List<AgentTool> = registered.map { it.toAgentTool() }

  @Suppress("UNCHECKED_CAST")
  private fun RegisteredMcpTool.toAgentTool() =
    AgentTool(
      name = tool.name(),
      title = tool.title(),
      description = tool.description(),
      inputSchema = objectMapper.convertValue(tool.inputSchema(), Map::class.java) as Map<String, Any?>,
      destructive = effect.destructive,
      call = { arguments ->
        val result = handler(McpSchema.CallToolRequest(tool.name(), arguments))
        val text = result.content().filterIsInstance<McpSchema.TextContent>().joinToString("\n") { it.text() }
        AgentToolResult(text, result.isError == true)
      },
    )
}
