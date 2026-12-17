package io.tolgee.ee.data.assistant

data class AssistantMessageRequest(
  val conversationId: Long? = null,
  val projectId: Long? = null,
  val provider: String? = null,
  val message: String? = null,
  val approval: AssistantApproval? = null,
)

data class AssistantApproval(
  val toolCallId: String,
  val approved: Boolean,
)
