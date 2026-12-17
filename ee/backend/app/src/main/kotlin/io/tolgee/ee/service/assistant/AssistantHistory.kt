package io.tolgee.ee.service.assistant

import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmToolCall
import io.tolgee.model.assistant.AssistantMessage
import io.tolgee.model.assistant.AssistantToolCall
import io.tolgee.model.assistant.AssistantToolCall.Status

private const val MAX_EARLIER_TOOL_RESULT_LENGTH = 1_000
private val FINISHED_STATUSES = setOf(Status.DONE, Status.ERROR, Status.DECLINED)

/** The webapp parses these stored results (the project card reads create_project's id), so they stay whole, also for the model. */
private val RESULTS_READ_BY_THE_CHAT = setOf("create_project")

fun MutableList<AssistantMessage>.closeEarlierTurns() {
  replaceAll { stored ->
    stored.copy(
      toolCalls =
        stored.toolCalls.map {
          when (it.status) {
            Status.PENDING_APPROVAL ->
              it.copy(status = Status.DECLINED, result = "The user sent a new message instead of approving.")
            Status.QUEUED -> it.copy(status = Status.DECLINED, result = "Not run.")
            Status.RUNNING -> it.copy(status = Status.ERROR, result = "Interrupted before it finished.")
            else -> it.shortenedResult()
          }
        },
    )
  }
}

private fun AssistantToolCall.shortenedResult(): AssistantToolCall {
  if (name in RESULTS_READ_BY_THE_CHAT) return this
  return copy(result = result?.cutTo(MAX_EARLIER_TOOL_RESULT_LENGTH, "shortened"))
}

// shortcut: results of earlier turns are cut and nothing is dropped, add a total budget or summaries for very long conversations
fun List<AssistantMessage>.toLlmMessages(): List<LlmChatMessage> =
  flatMap { message ->
    if (message.role == AssistantMessage.Role.USER) {
      return@flatMap listOf(LlmChatMessage(LlmChatMessage.Role.USER, message.text.orEmpty()))
    }
    // providers reject an assistant message without content
    if (message.toolCalls.isEmpty() && message.text.isNullOrBlank()) return@flatMap emptyList()
    val assistant =
      LlmChatMessage(
        LlmChatMessage.Role.ASSISTANT,
        message.text,
        message.toolCalls.map { LlmToolCall(it.id, it.name, it.arguments) },
      )
    val results =
      message.toolCalls
        .filter { it.status in FINISHED_STATUSES }
        .map {
          LlmChatMessage(
            LlmChatMessage.Role.TOOL,
            it.result.orEmpty(),
            toolCallId = it.id,
            isError = it.status != Status.DONE,
          )
        }
    listOf(assistant) + results
  }

fun String.cutTo(
  max: Int,
  marker: String,
): String {
  if (length <= max) return this
  return take(max).dropLastWhile { it.isHighSurrogate() } + "\n[$marker]"
}
