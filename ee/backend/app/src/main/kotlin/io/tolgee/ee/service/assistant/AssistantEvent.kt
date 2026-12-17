package io.tolgee.ee.service.assistant

import io.tolgee.model.assistant.AssistantToolCall

sealed class AssistantEvent(
  val type: String,
) {
  class Conversation(
    val id: Long,
    val title: String,
  ) : AssistantEvent("conversation")

  class Text(
    val text: String,
  ) : AssistantEvent("text")

  class TextDelta(
    val text: String,
  ) : AssistantEvent("text_delta")

  class ToolStarted(
    val toolCall: AssistantToolCall,
  ) : AssistantEvent("tool_started")

  class ToolFinished(
    val toolCall: AssistantToolCall,
  ) : AssistantEvent("tool_finished")

  class ApprovalRequired(
    val toolCall: AssistantToolCall,
  ) : AssistantEvent("approval_required")

  class Error(
    val code: String,
  ) : AssistantEvent("error")

  object Done : AssistantEvent("done")
}
