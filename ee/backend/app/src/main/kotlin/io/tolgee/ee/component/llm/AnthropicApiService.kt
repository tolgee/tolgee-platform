package io.tolgee.ee.component.llm

import com.fasterxml.jackson.annotation.JsonInclude
import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmToolCall
import io.tolgee.dtos.PromptResult
import io.tolgee.exceptions.LlmEmptyResponseException
import io.tolgee.exceptions.LlmProviderMaxTokensExceededException
import io.tolgee.util.Logging
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Scope
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.exchange

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class AnthropicApiService :
  AbstractLlmApiService(),
  Logging {
  override fun defaultAttempts(): List<Int> = listOf(60, 120)

  override fun translate(
    params: LlmParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): PromptResult {
    val messages = getMessages(params)

    val response = post(getRequestBody(params, config, messages), config, restTemplate)

    return PromptResult(
      response.body
        ?.content
        ?.firstNotNullOfOrNull { it.text }
        ?: throw LlmEmptyResponseException(),
      usage =
        response.body?.usage?.let {
          PromptResult.Usage(
            inputTokens = it.input_tokens,
            outputTokens = it.output_tokens,
          )
        },
    )
  }

  override val supportsChat = true

  override fun chat(
    params: LlmChatParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: ((String) -> Unit)?,
  ): LlmChatResult {
    val requestBody =
      RequestBody(
        messages = getChatMessages(params.messages),
        model = config.model,
        max_tokens = config.maxTokens,
        // shortcut: thinking is off in chat because thinking blocks are not sent back in the tool loop, store and replay them to enable it
        thinking = null,
        output_config = config.reasoningEffort?.takeIf { it.isNotBlank() }?.let { OutputConfig(effort = it) },
        system = params.system,
        tools =
          params.tools
            .map { mapOf("name" to it.name, "description" to it.description, "input_schema" to it.inputSchema) }
            .ifEmpty { null },
        stream = onTextDelta != null,
      )

    if (onTextDelta != null) return streamChat(requestBody, config, restTemplate, onTextDelta)

    val response = post(requestBody, config, restTemplate)
    val content = response.body?.content.orEmpty()
    val text =
      content
        .filter { it.type == "text" }
        .mapNotNull { it.text }
        .joinToString("")
    val toolCalls =
      content
        .filter { it.type == "tool_use" }
        .map { LlmToolCall(it.id!!, it.name!!, it.input.orEmpty()) }
    return chatResult(
      text,
      toolCalls,
      response.body?.usage?.let {
        PromptResult.Usage(inputTokens = it.input_tokens, outputTokens = it.output_tokens)
      },
    )
  }

  private fun streamChat(
    requestBody: RequestBody,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: (String) -> Unit,
  ): LlmChatResult {
    val text = StringBuilder()
    val toolCalls = sortedMapOf<Int, StreamedToolCall>()
    var inputTokens: Long? = null
    var outputTokens: Long? = null
    var stopReason: String? = null
    postStream(restTemplate, url(config), HttpEntity(requestBody, getHeaders(config))) { event ->
      val usage = event.get("message")?.get("usage") ?: event.get("usage")
      usage?.get("input_tokens")?.takeIf { it.isNumber }?.let { inputTokens = it.asLong() }
      usage?.get("output_tokens")?.takeIf { it.isNumber }?.let { outputTokens = it.asLong() }
      when (event.get("type")?.asString()) {
        "content_block_start" -> {
          val block = event.get("content_block")
          if (block.get("type").asString() != "tool_use") return@postStream
          toolCalls[event.get("index").asInt()] =
            StreamedToolCall(block.get("id").asString(), block.get("name").asString())
        }

        "content_block_delta" -> {
          val delta = event.get("delta")
          when (delta.get("type").asString()) {
            "text_delta" -> {
              val fragment = delta.get("text").asString()
              text.append(fragment)
              onTextDelta(fragment)
            }

            "input_json_delta" ->
              toolCalls[event.get("index").asInt()]?.arguments?.append(delta.get("partial_json").asString())
          }
        }

        "message_delta" -> stopReason = event.get("delta")?.get("stop_reason")?.asString()
      }
    }
    if (stopReason == "max_tokens") throw LlmProviderMaxTokensExceededException()
    return chatResult(
      text.toString(),
      toolCalls.values.map { it.toToolCall() },
      PromptResult.Usage(inputTokens = inputTokens, outputTokens = outputTokens),
    )
  }

  private fun getChatMessages(chatMessages: List<LlmChatMessage>): List<RequestMessage> {
    val messages = mutableListOf<RequestMessage>()
    for (message in chatMessages) {
      when (message.role) {
        LlmChatMessage.Role.USER -> messages.add(RequestMessage(role = "user", content = message.text ?: ""))
        LlmChatMessage.Role.ASSISTANT ->
          messages.add(RequestMessage(role = "assistant", content = assistantBlocks(message)))
        LlmChatMessage.Role.TOOL -> addToolResult(messages, message)
      }
    }
    return messages
  }

  /** Anthropic wants the results of one step's tool calls together in one user message. */
  private fun addToolResult(
    messages: MutableList<RequestMessage>,
    message: LlmChatMessage,
  ) {
    @Suppress("UNCHECKED_CAST")
    val openResults = messages.lastOrNull()?.takeIf { it.role == "user" }?.content as? MutableList<Map<String, Any?>>
    if (openResults != null) {
      openResults.add(toolResultBlock(message))
      return
    }
    messages.add(RequestMessage(role = "user", content = mutableListOf(toolResultBlock(message))))
  }

  private fun toolResultBlock(message: LlmChatMessage): Map<String, Any?> =
    mapOf(
      "type" to "tool_result",
      "tool_use_id" to message.toolCallId,
      "content" to (message.text ?: ""),
      "is_error" to message.isError,
    )

  private fun assistantBlocks(message: LlmChatMessage): List<Map<String, Any?>> {
    // Anthropic rejects a request containing an empty text block
    val textBlock = message.text?.takeIf { it.isNotBlank() }?.let { mapOf("type" to "text", "text" to it) }
    return listOfNotNull(textBlock) +
      message.toolCalls.map { mapOf("type" to "tool_use", "id" to it.id, "name" to it.name, "input" to it.arguments) }
  }

  private fun post(
    requestBody: RequestBody,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): ResponseEntity<ResponseBody> {
    val request = HttpEntity(requestBody, getHeaders(config))

    val response: ResponseEntity<ResponseBody> =
      restTemplate.exchange<ResponseBody>(
        url(config),
        HttpMethod.POST,
        request,
      )

    setSentryContext(request, response)

    if (response.body?.stop_reason == "max_tokens") {
      throw LlmProviderMaxTokensExceededException()
    }
    return response
  }

  private fun getRequestBody(
    params: LlmParams,
    config: LlmProviderInterface,
    messages: List<RequestMessage>,
  ): RequestBody {
    return RequestBody(
      messages = messages,
      model = config.model,
      max_tokens = config.maxTokens,
      thinking = config.thinking?.takeIf { it.isNotBlank() }?.let { Thinking(type = it) },
      output_config = getOutputConfig(params, config),
    )
  }

  private fun getOutputConfig(
    params: LlmParams,
    config: LlmProviderInterface,
  ): OutputConfig? {
    val format = getOutputFormat(params, config)
    val effort = config.reasoningEffort?.takeIf { it.isNotBlank() }
    if (format == null && effort == null) return null
    return OutputConfig(format = format, effort = effort)
  }

  private fun getOutputFormat(
    params: LlmParams,
    config: LlmProviderInterface,
  ): OutputFormat? {
    if (!params.shouldOutputJson || config.format != "json_schema") return null
    return OutputFormat(schema = params.responseSchema.schema)
  }

  private fun url(config: LlmProviderInterface) = "${config.apiUrl}/v1/messages"

  private fun getHeaders(config: LlmProviderInterface): HttpHeaders {
    val headers = HttpHeaders()
    headers.set("content-type", "application/json")
    headers.set("anthropic-version", "2023-06-01")
    headers.set("x-api-key", config.apiKey)
    return headers
  }

  private fun getMessages(params: LlmParams): MutableList<RequestMessage> {
    val inputMessages = params.messages.toMutableList()

    val messages = mutableListOf<RequestMessage>()

    inputMessages.forEach {
      if (it.type == LlmParams.Companion.LlmMessageType.TEXT && it.text != null) {
        messages.add(RequestMessage(role = "user", content = it.text!!))
      } else if (it.type == LlmParams.Companion.LlmMessageType.IMAGE && it.image != null) {
        messages.add(
          RequestMessage(
            role = "user",
            content =
              listOf(
                RequestMessageContent(
                  type = "image",
                  source =
                    RequestImage(
                      data = it.image!!,
                    ),
                ),
              ),
          ),
        )
      }
    }

    if (params.shouldOutputJson) {
      messages.add(
        RequestMessage(
          role = "user",
          content = "Return valid JSON and only JSON! Output message is parsed by machine!",
        ),
      )
    }
    return messages
  }

  /**
   * Data structure for mapping the AzureCognitive JSON response objects.
   */
  companion object {
    @Suppress("unused")
    class RequestBody(
      val max_tokens: Long = 1000,
      val stream: Boolean = false,
      val messages: List<RequestMessage>,
      val model: String?,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val thinking: Thinking?,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val output_config: OutputConfig? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val system: String? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val tools: List<Any>? = null,
    )

    class Thinking(
      val type: String,
    )

    @JsonInclude(JsonInclude.Include.NON_NULL)
    class OutputConfig(
      val format: OutputFormat? = null,
      val effort: String? = null,
    )

    class OutputFormat(
      val schema: Map<String, Any>,
      val type: String = "json_schema",
    )

    class RequestMessage(
      val role: String,
      val content: Any,
    )

    class RequestMessageContent(
      val type: String,
      val source: RequestImage,
    )

    class RequestImage(
      val type: String = "base64",
      val media_type: String = "image/png",
      val data: String,
    )

    class ResponseBody(
      val content: List<ResponseMessage>,
      val usage: ResponseUsage,
      val stop_reason: String? = null,
    )

    class ResponseMessage(
      val type: String? = null,
      val text: String? = null,
      val id: String? = null,
      val name: String? = null,
      val input: Map<String, Any?>? = null,
    )

    class ResponseUsage(
      val input_tokens: Long,
      val output_tokens: Long,
    )
  }
}
