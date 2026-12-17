package io.tolgee.ee.unit

import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmToolCall
import io.tolgee.dtos.LlmToolDefinition
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.component.llm.AnthropicApiService
import io.tolgee.exceptions.FailedDependencyException
import io.tolgee.exceptions.LlmEmptyResponseException
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue

class AnthropicChatTest {
  private val service = AnthropicApiService()

  @Test
  fun `sends system, conversation and tools in the messages format`() {
    var body: String? = null

    service.chat(createParams(), createConfig(), stubLlmRestTemplate(RESPONSE) { body = it })

    val bodyMap = jacksonObjectMapper().readValue<Map<String, Any?>>(body!!)
    bodyMap["model"].assert.isEqualTo("claude-sonnet-4-5")
    bodyMap["max_tokens"].assert.isEqualTo(1000)
    bodyMap["system"].assert.isEqualTo("You are a helper")
    bodyMap["messages"].assert.isEqualTo(
      listOf(
        mapOf("role" to "user", "content" to "Compare projects"),
        mapOf(
          "role" to "assistant",
          "content" to
            listOf(
              mapOf("type" to "text", "text" to "Looking"),
              mapOf("type" to "tool_use", "id" to "tu_1", "name" to "get_project", "input" to mapOf("id" to 1)),
              mapOf("type" to "tool_use", "id" to "tu_2", "name" to "get_project", "input" to mapOf("id" to 2)),
            ),
        ),
        mapOf(
          "role" to "user",
          "content" to
            listOf(
              mapOf("type" to "tool_result", "tool_use_id" to "tu_1", "content" to "Demo", "is_error" to false),
              mapOf("type" to "tool_result", "tool_use_id" to "tu_2", "content" to "", "is_error" to true),
            ),
        ),
      ),
    )
    bodyMap["tools"].assert.isEqualTo(
      listOf(mapOf("name" to "get_project", "description" to "Gets a project", "input_schema" to SCHEMA)),
    )
  }

  @Test
  fun `does not send thinking even when the provider config enables it`() {
    var body: String? = null

    service.chat(createParams(), createConfig(), stubLlmRestTemplate(RESPONSE) { body = it })

    jacksonObjectMapper()
      .readValue<Map<String, Any?>>(body!!)
      .containsKey("thinking")
      .assert
      .isFalse()
  }

  @Test
  fun `returns joined text, tool calls and usage`() {
    val result = service.chat(createParams(), createConfig(), stubLlmRestTemplate(RESPONSE))

    result.text.assert.isEqualTo("Let me check")
    result.toolCalls.assert.isEqualTo(listOf(LlmToolCall("tu_3", "get_project", mapOf("id" to 5))))
    result.usage.assert.isEqualTo(PromptResult.Usage(inputTokens = 10, outputTokens = 5))
  }

  @Test
  fun `throws empty response when there is neither text nor a tool call`() {
    val restTemplate =
      stubLlmRestTemplate("""{"content": [{"type": "thinking", "thinking": "hmm"}], "usage": {"input_tokens": 1}}""")

    assertThatThrownBy { service.chat(createParams(), createConfig(), restTemplate) }
      .isInstanceOf(LlmEmptyResponseException::class.java)
  }

  @Test
  fun `blank text with a tool call becomes null text`() {
    val restTemplate =
      stubLlmRestTemplate(
        """
        {"content": [
          {"type": "text", "text": " \n"},
          {"type": "tool_use", "id": "tu_3", "name": "get_project", "input": {}}
        ], "usage": {"input_tokens": 1}}
        """,
      )

    val result = service.chat(createParams(), createConfig(), restTemplate)

    result.text.assert.isNull()
    result.toolCalls.assert.hasSize(1)
  }

  @Test
  fun `streams text deltas and returns the same result as without streaming`() {
    var body: String? = null
    val deltas = mutableListOf<String>()

    val result =
      service.chat(createParams(), createConfig(), stubLlmRestTemplate(STREAM) { body = it }) { deltas += it }

    deltas.assert.isEqualTo(listOf("Let me ", "check"))
    result.text.assert.isEqualTo("Let me check")
    result.toolCalls.assert.isEqualTo(listOf(LlmToolCall("tu_3", "get_project", mapOf("id" to 5))))
    result.usage.assert.isEqualTo(PromptResult.Usage(inputTokens = 10, outputTokens = 5))
    jacksonObjectMapper()
      .readValue<Map<String, Any?>>(body!!)["stream"]
      .assert
      .isEqualTo(true)
  }

  @Test
  fun `an error event mid-stream fails the call`() {
    val stream =
      """
event: message_start
data: {"type":"message_start","message":{"content":[],"usage":{"input_tokens":10,"output_tokens":1}}}

event: error
data: {"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}

"""

    assertThatThrownBy { service.chat(createParams(), createConfig(), stubLlmRestTemplate(stream)) {} }
      .isInstanceOf(FailedDependencyException::class.java)
  }

  private fun createParams() =
    LlmChatParams(
      system = "You are a helper",
      messages =
        listOf(
          LlmChatMessage(LlmChatMessage.Role.USER, text = "Compare projects"),
          LlmChatMessage(
            LlmChatMessage.Role.ASSISTANT,
            text = "Looking",
            toolCalls =
              listOf(
                LlmToolCall("tu_1", "get_project", mapOf("id" to 1)),
                LlmToolCall("tu_2", "get_project", mapOf("id" to 2)),
              ),
          ),
          LlmChatMessage(LlmChatMessage.Role.TOOL, text = "Demo", toolCallId = "tu_1"),
          LlmChatMessage(LlmChatMessage.Role.TOOL, toolCallId = "tu_2", isError = true),
        ),
      tools = listOf(LlmToolDefinition("get_project", "Gets a project", SCHEMA)),
    )

  private fun createConfig(): LlmProviderInterface {
    return object : LlmProviderInterface {
      override var name = "test-anthropic"
      override var type = LlmProviderType.ANTHROPIC
      override var priority: LlmProviderPriority? = LlmProviderPriority.HIGH
      override var apiKey: String? = "test-key"
      override var apiUrl: String? = "https://api.anthropic.com"
      override var model: String? = "claude-sonnet-4-5"
      override var format: String? = null
      override var deployment: String? = null
      override var reasoningEffort: String? = null
      override var thinking: String? = "adaptive"
      override var maxTokens: Long = 1000
      override var tokenPriceInCreditsInput: Double? = null
      override var tokenPriceInCreditsOutput: Double? = null
      override var attempts: List<Int>? = null
    }
  }

  companion object {
    val SCHEMA = mapOf("type" to "object", "properties" to mapOf("id" to mapOf("type" to "integer")))

    private const val STREAM =
      """
event: message_start
data: {"type":"message_start","message":{"id":"msg_1","type":"message","role":"assistant","content":[],"stop_reason":null,"usage":{"input_tokens":10,"output_tokens":1}}}

event: content_block_start
data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

event: ping
data: {"type": "ping"}

event: content_block_delta
data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"Let me "}}

event: content_block_delta
data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"check"}}

event: content_block_stop
data: {"type":"content_block_stop","index":0}

event: content_block_start
data: {"type":"content_block_start","index":1,"content_block":{"type":"tool_use","id":"tu_3","name":"get_project","input":{}}}

event: content_block_delta
data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":""}}

event: content_block_delta
data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":"{\"id\""}}

event: content_block_delta
data: {"type":"content_block_delta","index":1,"delta":{"type":"input_json_delta","partial_json":": 5}"}}

event: content_block_stop
data: {"type":"content_block_stop","index":1}

event: message_delta
data: {"type":"message_delta","delta":{"stop_reason":"tool_use","stop_sequence":null},"usage":{"output_tokens":5}}

event: message_stop
data: {"type":"message_stop"}

"""

    private const val RESPONSE =
      """
      {
        "content": [
          {"type": "thinking", "thinking": "hmm"},
          {"type": "text", "text": "Let me "},
          {"type": "text", "text": "check"},
          {"type": "tool_use", "id": "tu_3", "name": "get_project", "input": {"id": 5}}
        ],
        "usage": {"input_tokens": 10, "output_tokens": 5},
        "stop_reason": "tool_use"
      }
      """
  }
}
