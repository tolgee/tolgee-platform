package io.tolgee.ee.component.llm

import com.fasterxml.jackson.annotation.JsonInclude
import io.sentry.Sentry
import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmResponseSchema
import io.tolgee.dtos.LlmToolCall
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.api.v2.hateoas.model.prompt.PromptResponseUsageModel
import io.tolgee.exceptions.LlmContentFilterException
import io.tolgee.exceptions.LlmEmptyResponseException
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.util.Logging
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Scope
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestTemplate

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class OpenaiApiService :
  AbstractLlmApiService(),
  Logging {
  override fun defaultAttempts(): List<Int> = listOf(60, 120)

  override fun translate(
    params: LlmParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): PromptResult {
    val content = getContent(params)

    val messages = listOf(RequestMessage(role = "user", content = content))

    val requestBody =
      RequestBody(
        max_completion_tokens = config.maxTokens,
        messages = messages,
        response_format =
          if (params.shouldOutputJson) {
            when (config.format) {
              "json_schema" -> RequestResponseFormat.of(params.responseSchema)
              else -> null
            }
          } else {
            null
          },
        model = config.model,
        reasoning_effort = config.reasoningEffort,
      )

    val response = post(requestBody, config, restTemplate)

    return PromptResult(
      response =
        response.body
          ?.choices
          ?.firstOrNull()
          ?.message
          ?.content
          ?: throw LlmEmptyResponseException(),
      usage = response.body?.usage?.toUsage(),
    )
  }

  override val supportsChat = true

  override fun chat(
    params: LlmChatParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: ((String) -> Unit)?,
  ): LlmChatResult {
    val messages =
      listOf(mapOf("role" to "system", "content" to params.system)) + params.messages.map { toRequestMessage(it) }
    val tools =
      params.tools.map {
        mapOf(
          "type" to "function",
          "function" to mapOf("name" to it.name, "description" to it.description, "parameters" to it.inputSchema),
        )
      }

    val requestBody =
      RequestBody(
        max_completion_tokens = config.maxTokens,
        messages = messages,
        model = config.model,
        reasoning_effort = config.reasoningEffort,
        tools = tools.ifEmpty { null },
        stream = onTextDelta != null,
        stream_options = onTextDelta?.let { mapOf("include_usage" to true) },
      )

    if (onTextDelta != null) return streamChat(requestBody, config, restTemplate, onTextDelta)

    val response = post(requestBody, config, restTemplate)
    val message =
      response.body
        ?.choices
        ?.firstOrNull()
        ?.message
    val toolCalls =
      message?.tool_calls.orEmpty().map {
        LlmToolCall(it.id, it.function.name, parseToolArguments(it.function.arguments))
      }
    return chatResult(message?.content, toolCalls, response.body?.usage?.toUsage())
  }

  private fun streamChat(
    requestBody: RequestBody,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: (String) -> Unit,
  ): LlmChatResult {
    val text = StringBuilder()
    val toolCalls = sortedMapOf<Int, StreamedToolCall>()
    var usage: PromptResult.Usage? = null
    withContentFilterCheck {
      postStream(restTemplate, url(config), HttpEntity(requestBody, headers(config))) { chunk ->
        chunk.get("usage")?.takeUnless { it.isNull }?.let {
          usage =
            PromptResult.Usage(
              inputTokens = it.get("prompt_tokens")?.asLong(),
              outputTokens = it.get("completion_tokens")?.asLong(),
              cachedTokens = it.get("prompt_tokens_details")?.get("cached_tokens")?.asLong(),
            )
        }
        val delta = chunk.get("choices")?.firstOrNull()?.get("delta") ?: return@postStream
        delta.get("content")?.takeIf { it.isString }?.asString()?.takeIf { it.isNotEmpty() }?.let {
          text.append(it)
          onTextDelta(it)
        }
        delta.get("tool_calls")?.forEach { fragment ->
          val function = fragment.get("function")
          val call =
            toolCalls.getOrPut(fragment.get("index").asInt()) {
              StreamedToolCall(fragment.get("id").asString(), function.get("name").asString())
            }
          function?.get("arguments")?.takeIf { it.isString }?.let { call.arguments.append(it.asString()) }
        }
      }
    }
    return chatResult(text.toString(), toolCalls.values.map { it.toToolCall() }, usage)
  }

  private fun toRequestMessage(message: LlmChatMessage): Map<String, Any?> =
    when (message.role) {
      LlmChatMessage.Role.USER -> mapOf("role" to "user", "content" to (message.text ?: ""))
      LlmChatMessage.Role.TOOL ->
        mapOf("role" to "tool", "tool_call_id" to message.toolCallId, "content" to (message.text ?: ""))
      LlmChatMessage.Role.ASSISTANT ->
        buildMap {
          put("role", "assistant")
          put("content", message.text ?: "")
          if (message.toolCalls.isNotEmpty()) {
            put(
              "tool_calls",
              message.toolCalls.map {
                mapOf(
                  "id" to it.id,
                  "type" to "function",
                  "function" to mapOf("name" to it.name, "arguments" to llmJsonMapper.writeValueAsString(it.arguments)),
                )
              },
            )
          }
        }
    }

  private fun post(
    requestBody: RequestBody,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): ResponseEntity<ResponseBody> {
    val request = HttpEntity(requestBody, headers(config))

    val response: ResponseEntity<ResponseBody> =
      withContentFilterCheck {
        restTemplate.exchange(
          url(config),
          HttpMethod.POST,
          request,
          ResponseBody::class.java,
        )
      }

    setSentryContext(request, response)
    return response
  }

  private fun headers(config: LlmProviderInterface): HttpHeaders {
    val headers = HttpHeaders()
    headers.set("content-type", "application/json")
    headers.set("Authorization", "Bearer ${config.apiKey}")
    headers.set("api-key", config.apiKey)
    return headers
  }

  private fun url(config: LlmProviderInterface): String {
    if (config.type === LlmProviderType.OPENAI) return "${config.apiUrl}/v1/chat/completions"
    return "${config.apiUrl}/openai/deployments/${config.deployment}/chat/completions?api-version=2025-01-01-preview"
  }

  private fun <T> withContentFilterCheck(call: () -> T): T =
    try {
      call()
    } catch (e: HttpClientErrorException) {
      if (e.statusCode == HttpStatus.BAD_REQUEST) {
        val body = parseErrorBody(e)
        if (body?.get("error")?.get("code")?.asString() == "content_filter") {
          throw LlmContentFilterException()
        }
      }
      throw e
    }

  fun getContent(params: LlmParams): MutableList<RequestMessageContent> {
    val content = mutableListOf<RequestMessageContent>()

    params.messages.forEach {
      if (
        it.type == LlmParams.Companion.LlmMessageType.TEXT &&
        it.text != null
      ) {
        content.add(RequestMessageContent("text", text = it.text!!))
      } else if (
        it.type == LlmParams.Companion.LlmMessageType.IMAGE &&
        it.image != null
      ) {
        content.add(
          RequestMessageContent(
            type = "image_url",
            image_url =
              RequestImageUrl(
                "data:image/jpeg;base64,${it.image}",
              ),
          ),
        )
      }
    }

    if (params.shouldOutputJson) {
      content.add(
        RequestMessageContent(type = "text", text = "Strictly return only valid json!"),
      )
    }

    return content
  }

  /**
   * Data structure for mapping the AzureCognitive JSON response objects.
   */
  companion object {
    @Suppress("unused")
    class RequestBody(
      val max_completion_tokens: Long = 800,
      val stream: Boolean = false,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val response_format: RequestResponseFormat? = null,
      val messages: List<Any>,
      val model: String?,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val reasoning_effort: String? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val temperature: Long? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val tools: List<Any>? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val stream_options: Map<String, Any>? = null,
    )

    class RequestMessage(
      val role: String,
      val content: Any,
    )

    class RequestMessageContent(
      val type: String,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val image_url: RequestImageUrl? = null,
      @JsonInclude(JsonInclude.Include.NON_NULL)
      val text: String? = null,
    )

    class RequestImageUrl(
      val url: String,
    )

    class RequestResponseFormat(
      val type: String = "json_schema",
      val json_schema: Map<String, Any>,
    ) {
      companion object {
        fun of(schema: LlmResponseSchema) =
          RequestResponseFormat(
            json_schema =
              mapOf(
                "name" to schema.name,
                "schema" to schema.schema,
                "strict" to true,
              ),
          )
      }
    }

    class ResponseBody(
      val choices: List<ResponseChoice>,
      val usage: ResponseUsage,
    )

    class ResponseChoice(
      val message: ResponseMessage,
    )

    class ResponseMessage(
      val content: String?,
      val tool_calls: List<ResponseToolCall>? = null,
    )

    class ResponseToolCall(
      val id: String,
      val function: ResponseFunction,
    )

    class ResponseFunction(
      val name: String,
      val arguments: String,
    )

    class ResponseUsage(
      val prompt_tokens: Long,
      val completion_tokens: Long,
      val total_tokens: Long,
      val prompt_tokens_details: ResponsePromptTokenDetails?,
      val completion_tokens_details: ResponseCompletionTokenDetails?,
    )

    private fun ResponseUsage.toUsage() =
      PromptResult.Usage(
        inputTokens = prompt_tokens,
        outputTokens = completion_tokens,
        cachedTokens = prompt_tokens_details?.cached_tokens,
      )

    class ResponsePromptTokenDetails(
      val cached_tokens: Long,
    )

    class ResponseCompletionTokenDetails(
      val reasoning_tokens: Long,
      val accepted_prediction_tokens: Long,
      val rejected_prediction_tokens: Long,
    )
  }
}
