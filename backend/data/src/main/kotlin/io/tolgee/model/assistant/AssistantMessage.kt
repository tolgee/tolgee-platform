package io.tolgee.model.assistant

data class AssistantMessage(
  val role: Role,
  val text: String? = null,
  val toolCalls: List<AssistantToolCall> = emptyList(),
) {
  enum class Role { USER, ASSISTANT }
}

data class AssistantToolCall(
  val id: String,
  val name: String,
  val title: String,
  val arguments: Map<String, Any?>,
  val status: Status,
  val result: String? = null,
) {
  enum class Status { QUEUED, PENDING_APPROVAL, RUNNING, DONE, ERROR, DECLINED }
}
