package io.tolgee.component.agentTools

class AgentTool(
  val name: String,
  val title: String,
  val description: String,
  val inputSchema: Map<String, Any?>,
  val destructive: Boolean,
  val call: (arguments: Map<String, Any?>) -> AgentToolResult,
)

data class AgentToolResult(
  val text: String,
  val isError: Boolean,
)

interface AgentToolRegistry {
  val tools: List<AgentTool>
}
