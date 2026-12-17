package io.tolgee.ee.component.llm

import io.sentry.Sentry
import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.constants.Message
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmToolCall
import io.tolgee.dtos.PromptResult
import io.tolgee.exceptions.BadRequestException
import io.tolgee.exceptions.FailedDependencyException
import io.tolgee.exceptions.LlmEmptyResponseException
import org.slf4j.LoggerFactory
import org.springframework.http.HttpEntity
import org.springframework.http.HttpMethod
import org.springframework.http.ResponseEntity
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResponseExtractor
import org.springframework.web.client.RestTemplate
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue

val DEFAULT_ATTEMPTS = listOf(30)

internal val llmJsonMapper = jacksonObjectMapper()

internal fun parseToolArguments(json: String): Map<String, Any?> = llmJsonMapper.readValue(json.ifBlank { "{}" })

abstract class AbstractLlmApiService {
  private val logger = LoggerFactory.getLogger(AbstractLlmApiService::class.java)

  abstract fun translate(
    params: LlmParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): PromptResult

  open val supportsChat: Boolean = false

  open fun chat(
    params: LlmChatParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: ((String) -> Unit)? = null,
  ): LlmChatResult = throw BadRequestException(Message.LLM_PROVIDER_DOES_NOT_SUPPORT_CHAT)

  protected fun chatResult(
    text: String?,
    toolCalls: List<LlmToolCall>,
    usage: PromptResult.Usage?,
  ): LlmChatResult {
    val nonBlankText = text?.ifBlank { null }
    if (nonBlankText == null && toolCalls.isEmpty()) throw LlmEmptyResponseException()
    return LlmChatResult(text = nonBlankText, toolCalls = toolCalls, usage = usage)
  }

  protected fun postStream(
    restTemplate: RestTemplate,
    url: String,
    request: HttpEntity<*>,
    onData: (JsonNode) -> Unit,
  ) {
    restTemplate.execute(
      url,
      HttpMethod.POST,
      restTemplate.httpEntityCallback<Any>(request),
      ResponseExtractor { response ->
        response.body.bufferedReader().useLines { lines ->
          for (line in lines) {
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data == "[DONE]") break
            val node = llmJsonMapper.readTree(data)
            node.get("error")?.takeUnless { it.isNull }?.let {
              throw FailedDependencyException(Message.LLM_PROVIDER_ERROR, listOf(it.toString()))
            }
            onData(node)
          }
        }
      },
    )
  }

  protected class StreamedToolCall(
    val id: String,
    val name: String,
  ) {
    val arguments = StringBuilder()

    fun toToolCall() = LlmToolCall(id, name, parseToolArguments(arguments.toString()))
  }

  /**
   * specify how many times and with what timeouts service should be called
   */
  open fun defaultAttempts(): List<Int> = DEFAULT_ATTEMPTS

  open fun parseErrorBody(ex: HttpClientErrorException): JsonNode? {
    val errorBody: String? = ex.responseBodyAsString
    if (!errorBody.isNullOrEmpty()) {
      val objectMapper = ObjectMapper()
      try {
        val errorResponse: JsonNode = objectMapper.readValue(errorBody)
        return errorResponse
      } catch (jsonEx: JacksonException) {
        logger.debug("Failed to parse error body: ${jsonEx.message}")
        return null
      }
    } else {
      // No error body available
      logger.debug("Bad request with no error body")
      return null
    }
  }

  protected fun setSentryContext(
    request: HttpEntity<*>,
    response: ResponseEntity<*>,
  ) {
    Sentry.configureScope { scope ->
      scope.setContexts("llmDiagnosticsRequestBody", request.body)
      scope.setContexts("llmDiagnosticsResponseBody", response.body)
      scope.setContexts("llmDiagnosticsResponseHeaders", response.headers)
    }
  }
}
