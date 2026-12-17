package io.tolgee.ee.unit

import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmToolCall
import io.tolgee.dtos.LlmToolDefinition
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.exceptions.LlmEmptyResponseException
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue

class OpenaiChatTest {
  private val service = OpenaiApiService()

  @Test
  fun `sends system, conversation and tools in the chat completions format`() {
    var body: String? = null

    service.chat(createParams(), createConfig(), stubLlmRestTemplate(RESPONSE) { body = it })

    val bodyMap = jacksonObjectMapper().readValue<Map<String, Any?>>(body!!)
    bodyMap["model"].assert.isEqualTo("openai/gpt-4o")
    bodyMap["max_completion_tokens"].assert.isEqualTo(1000)
    bodyMap["messages"].assert.isEqualTo(
      listOf(
        mapOf("role" to "system", "content" to "You are a helper"),
        mapOf("role" to "user", "content" to "List my projects"),
        mapOf(
          "role" to "assistant",
          "content" to "Looking",
          "tool_calls" to
            listOf(
              mapOf(
                "id" to "call_1",
                "type" to "function",
                "function" to mapOf("name" to "list_projects", "arguments" to """{"page":0}"""),
              ),
            ),
        ),
        mapOf("role" to "tool", "tool_call_id" to "call_1", "content" to "[\"Demo\"]"),
        mapOf("role" to "tool", "tool_call_id" to "call_0", "content" to ""),
        mapOf("role" to "user", "content" to ""),
        mapOf("role" to "assistant", "content" to ""),
      ),
    )
    bodyMap["tools"].assert.isEqualTo(
      listOf(
        mapOf(
          "type" to "function",
          "function" to
            mapOf(
              "name" to "list_projects",
              "description" to "Lists projects",
              "parameters" to SCHEMA,
            ),
        ),
      ),
    )
  }

  @Test
  fun `returns text, tool calls with parsed arguments and usage`() {
    val result = service.chat(createParams(), createConfig(), stubLlmRestTemplate(RESPONSE))

    result.text.assert.isEqualTo("Let me check")
    result.toolCalls.assert.isEqualTo(listOf(LlmToolCall("call_2", "get_project", mapOf("id" to 5))))
    result.usage.assert.isEqualTo(PromptResult.Usage(inputTokens = 10, outputTokens = 5, cachedTokens = 2))
  }

  @Test
  fun `throws empty response when there is neither text nor a tool call`() {
    val restTemplate =
      stubLlmRestTemplate("""{"choices": [{"message": {"role": "assistant"}}], "usage": {"prompt_tokens": 1}}""")

    assertThatThrownBy { service.chat(createParams(), createConfig(), restTemplate) }
      .isInstanceOf(LlmEmptyResponseException::class.java)
  }

  @Test
  fun `blank content with tool calls becomes null text`() {
    val restTemplate =
      stubLlmRestTemplate(
        """
        {"choices": [{"message": {"role": "assistant", "content": " \n", "tool_calls": [
          {"id": "call_2", "type": "function", "function": {"name": "get_project", "arguments": "{}"}}]}}],
         "usage": {"prompt_tokens": 1, "completion_tokens": 1}}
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

    deltas.assert.isEqualTo(listOf("Let me", " check"))
    result.text.assert.isEqualTo("Let me check")
    result.toolCalls.assert.isEqualTo(listOf(LlmToolCall("call_2", "get_project", mapOf("id" to 5))))
    result.usage.assert.isEqualTo(PromptResult.Usage(inputTokens = 10, outputTokens = 5, cachedTokens = 2))
    val bodyMap = jacksonObjectMapper().readValue<Map<String, Any?>>(body!!)
    bodyMap["stream"].assert.isEqualTo(true)
    bodyMap["stream_options"].assert.isEqualTo(mapOf("include_usage" to true))
  }

  private fun createParams() =
    LlmChatParams(
      system = "You are a helper",
      messages =
        listOf(
          LlmChatMessage(LlmChatMessage.Role.USER, text = "List my projects"),
          LlmChatMessage(
            LlmChatMessage.Role.ASSISTANT,
            text = "Looking",
            toolCalls = listOf(LlmToolCall("call_1", "list_projects", mapOf("page" to 0))),
          ),
          LlmChatMessage(LlmChatMessage.Role.TOOL, text = "[\"Demo\"]", toolCallId = "call_1"),
          LlmChatMessage(LlmChatMessage.Role.TOOL, toolCallId = "call_0"),
          LlmChatMessage(LlmChatMessage.Role.USER),
          LlmChatMessage(LlmChatMessage.Role.ASSISTANT),
        ),
      tools = listOf(LlmToolDefinition("list_projects", "Lists projects", SCHEMA)),
    )

  private fun createConfig(): LlmProviderInterface {
    return object : LlmProviderInterface {
      override var name = "test-openai"
      override var type = LlmProviderType.OPENAI
      override var priority: LlmProviderPriority? = LlmProviderPriority.HIGH
      override var apiKey: String? = "test-key"
      override var apiUrl: String? = "https://openrouter.ai/api"
      override var model: String? = "openai/gpt-4o"
      override var format: String? = null
      override var deployment: String? = null
      override var reasoningEffort: String? = null
      override var thinking: String? = null
      override var maxTokens: Long = 1000
      override var tokenPriceInCreditsInput: Double? = null
      override var tokenPriceInCreditsOutput: Double? = null
      override var attempts: List<Int>? = null
    }
  }

  companion object {
    val SCHEMA = mapOf("type" to "object", "properties" to mapOf("page" to mapOf("type" to "integer")))

    private const val STREAM =
      """
data: {"choices":[],"prompt_filter_results":[]}

data: {"choices":[{"index":0,"delta":{"role":"assistant","content":""},"finish_reason":null}],"usage":null}

data: {"choices":[{"index":0,"delta":{"content":"Let me"},"finish_reason":null}],"usage":null}

data: {"choices":[{"index":0,"delta":{"content":" check"},"finish_reason":null}],"usage":null}

data: {"choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"id":"call_2","type":"function","function":{"name":"get_project","arguments":""}}]},"finish_reason":null}]}

data: {"choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":{"arguments":"{\"id\""}}]},"finish_reason":null}]}

data: {"choices":[{"index":0,"delta":{"tool_calls":[{"index":0,"function":{"arguments":":5}"}}]},"finish_reason":null}]}

data: {"choices":[{"index":0,"delta":{},"finish_reason":"tool_calls"}],"usage":null}

data: {"choices":[],"usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15,"prompt_tokens_details":{"cached_tokens":2}}}

data: [DONE]

"""

    private const val RESPONSE =
      """
      {
        "choices": [{"message": {
          "role": "assistant",
          "content": "Let me check",
          "tool_calls": [{"id": "call_2", "type": "function", "function": {"name": "get_project", "arguments": "{\"id\":5}"}}]
        }}],
        "usage": {"prompt_tokens": 10, "completion_tokens": 5, "prompt_tokens_details": {"cached_tokens": 2}}
      }
      """
  }
}
