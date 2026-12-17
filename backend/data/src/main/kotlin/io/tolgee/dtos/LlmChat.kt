package io.tolgee.dtos

import io.tolgee.model.enums.LlmProviderPriority

data class LlmToolDefinition(
  val name: String,
  val description: String,
  val inputSchema: Map<String, Any?>,
)

data class LlmToolCall(
  val id: String,
  val name: String,
  val arguments: Map<String, Any?>,
)

data class LlmChatMessage(
  val role: Role,
  val text: String? = null,
  val toolCalls: List<LlmToolCall> = emptyList(),
  val toolCallId: String? = null,
  val isError: Boolean = false,
) {
  enum class Role { USER, ASSISTANT, TOOL }
}

class LlmChatParams(
  val system: String,
  val messages: List<LlmChatMessage>,
  val tools: List<LlmToolDefinition>,
  val priority: LlmProviderPriority = LlmProviderPriority.HIGH,
)

class LlmChatResult(
  val text: String?,
  val toolCalls: List<LlmToolCall>,
  val usage: PromptResult.Usage?,
  var price: Int = 0,
  var providerName: String? = null,
  var model: String? = null,
)
