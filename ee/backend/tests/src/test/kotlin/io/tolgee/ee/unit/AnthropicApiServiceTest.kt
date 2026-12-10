package io.tolgee.ee.unit

import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmResponseSchema
import io.tolgee.ee.component.llm.AnthropicApiService
import io.tolgee.exceptions.LlmProviderMaxTokensExceededException
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpRequest
import org.springframework.http.client.ClientHttpRequestFactory
import org.springframework.http.client.ClientHttpResponse
import org.springframework.web.client.RestTemplate
import tools.jackson.module.kotlin.jacksonObjectMapper
import tools.jackson.module.kotlin.readValue
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.URI

class AnthropicApiServiceTest {
  private lateinit var service: AnthropicApiService
  private val objectMapper = jacksonObjectMapper()
  private var capturedRequestBody: String? = null

  @BeforeEach
  fun setUp() {
    service = AnthropicApiService()
    capturedRequestBody = null
  }

  @Test
  fun `includes output_config when shouldOutputJson and format is json_schema`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate = createCapturingRestTemplate()

    service.translate(params, config, restTemplate)

    val bodyMap = requestBody()

    assertThat(bodyMap).containsKey("output_config")
    @Suppress("UNCHECKED_CAST")
    val outputConfig = bodyMap["output_config"] as Map<String, Any>

    @Suppress("UNCHECKED_CAST")
    val format = outputConfig["format"] as Map<String, Any>
    assertThat(format["type"]).isEqualTo("json_schema")
    @Suppress("UNCHECKED_CAST")
    val schema = format["schema"] as Map<String, Any>
    assertThat(schema["type"]).isEqualTo("object")
    assertThat(schema).containsKey("properties")
    @Suppress("UNCHECKED_CAST")
    val properties = schema["properties"] as Map<String, Any>
    assertThat(properties).containsKey("output")
    assertThat(properties).containsKey("contextDescription")
    assertThat(schema["required"]).isEqualTo(listOf("output", "contextDescription"))
    assertThat(schema["additionalProperties"]).isEqualTo(false)
  }

  @Test
  fun `sends the response schema from params when it is set`() {
    val schema = mapOf<String, Any>("type" to "object", "properties" to mapOf("issues" to mapOf("type" to "array")))
    val params = createParams(shouldOutputJson = true, responseSchema = LlmResponseSchema("review_response", schema))

    service.translate(params, createConfig(format = "json_schema"), createCapturingRestTemplate())

    val bodyMap = requestBody()

    @Suppress("UNCHECKED_CAST")
    val format = (bodyMap["output_config"] as Map<String, Any>)["format"] as Map<String, Any>
    assertThat(format["schema"]).isEqualTo(schema)
  }

  @Test
  fun `omits output_config when format is not json_schema`() {
    val config = createConfig(format = null)
    val params = createParams(shouldOutputJson = true)
    val restTemplate = createCapturingRestTemplate()

    service.translate(params, config, restTemplate)

    val bodyMap = requestBody()

    assertThat(bodyMap).doesNotContainKey("output_config")
  }

  @Test
  fun `does not send sampling parameters`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate = createCapturingRestTemplate()

    service.translate(params, config, restTemplate)

    val bodyMap = requestBody()

    assertThat(bodyMap).doesNotContainKey("temperature")
    assertThat(bodyMap).doesNotContainKey("top_p")
    assertThat(bodyMap).doesNotContainKey("top_k")
  }

  @Test
  fun `sends max_tokens from provider config`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate = createCapturingRestTemplate()

    service.translate(params, config, restTemplate)

    val bodyMap = requestBody()

    assertThat(bodyMap["max_tokens"]).isEqualTo(1000)
  }

  @Test
  fun `throws when response is truncated by max_tokens`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate = createCapturingRestTemplate(stopReason = "max_tokens")

    assertThatThrownBy { service.translate(params, config, restTemplate) }
      .isInstanceOf(LlmProviderMaxTokensExceededException::class.java)
  }

  @Test
  fun `sends the configured thinking type`() {
    val config = createConfig(thinking = "between_tools")

    service.translate(createParams(shouldOutputJson = true), config, createCapturingRestTemplate())

    val bodyMap = requestBody()

    assertThat(bodyMap["thinking"]).isEqualTo(mapOf("type" to "between_tools"))
  }

  @Test
  fun `omits thinking when not configured`() {
    val config = createConfig()

    service.translate(createParams(shouldOutputJson = true), config, createCapturingRestTemplate())

    val bodyMap = requestBody()

    assertThat(bodyMap).doesNotContainKey("thinking")
  }

  @Test
  fun `omits thinking when set to an empty value`() {
    val config = createConfig(thinking = "")

    service.translate(createParams(shouldOutputJson = true), config, createCapturingRestTemplate())

    assertThat(requestBody()).doesNotContainKey("thinking")
  }

  @Test
  fun `treats blank thinking and reasoning effort as not configured`() {
    val config = createConfig(thinking = " ", reasoningEffort = " ")

    service.translate(createParams(shouldOutputJson = false), config, createCapturingRestTemplate())

    val bodyMap = requestBody()

    assertThat(bodyMap).doesNotContainKey("thinking")
    assertThat(bodyMap).doesNotContainKey("output_config")
  }

  @Test
  fun `sends reasoning effort`() {
    val config = createConfig(reasoningEffort = "low")

    service.translate(createParams(shouldOutputJson = false), config, createCapturingRestTemplate())

    val bodyMap = requestBody()

    assertThat(bodyMap["output_config"]).isEqualTo(mapOf("effort" to "low"))
  }

  @Test
  fun `sends reasoning effort together with the json schema format`() {
    val config = createConfig(format = "json_schema", reasoningEffort = "high")

    service.translate(createParams(shouldOutputJson = true), config, createCapturingRestTemplate())

    val bodyMap = requestBody()

    val outputConfig = bodyMap["output_config"] as Map<*, *>
    assertThat(outputConfig["effort"]).isEqualTo("high")
    assertThat(outputConfig["format"]).isNotNull()
  }

  @Test
  fun `extracts text when response mixes thinking and text content items`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate =
      createCapturingRestTemplate(
        content =
          """[
          {"type":"thinking","thinking":"Reasoning about the translation..."},
          {"type":"text","text":"Ahoj svet"}
        ]""",
      )

    val result = service.translate(params, config, restTemplate)

    assertThat(result.response).isEqualTo("Ahoj svet")
  }

  @Test
  fun `parses response omitting output_tokens`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = true)
    val restTemplate =
      stubLlmRestTemplate(
        """{"content": [{"type": "text", "text": "Ahoj svet"}], "usage": {"input_tokens": 10}}""",
      )

    val result = service.translate(params, config, restTemplate)

    assertThat(result.usage?.inputTokens).isEqualTo(10)
    assertThat(result.usage?.outputTokens).isEqualTo(0)
  }

  @Test
  fun `omits output_config when shouldOutputJson is false`() {
    val config = createConfig(format = "json_schema")
    val params = createParams(shouldOutputJson = false)
    val restTemplate = createCapturingRestTemplate()

    service.translate(params, config, restTemplate)

    val bodyMap = requestBody()

    assertThat(bodyMap).doesNotContainKey("output_config")
  }

  private fun requestBody(): Map<String, Any> = objectMapper.readValue(capturedRequestBody!!)

  private fun createConfig(
    format: String? = null,
    reasoningEffort: String? = null,
    thinking: String? = null,
  ): LlmProviderInterface {
    return object : LlmProviderInterface {
      override var name = "test-anthropic"
      override var type = LlmProviderType.ANTHROPIC
      override var priority: LlmProviderPriority? = LlmProviderPriority.HIGH
      override var apiKey: String? = "test-key"
      override var apiUrl: String? = "https://api.anthropic.com"
      override var model: String? = "claude-sonnet-4-5-20250929"
      override var format: String? = format
      override var deployment: String? = null
      override var reasoningEffort: String? = reasoningEffort
      override var thinking: String? = thinking
      override var maxTokens: Long = 1000
      override var tokenPriceInCreditsInput: Double? = null
      override var tokenPriceInCreditsOutput: Double? = null
      override var attempts: List<Int>? = null
    }
  }

  private fun createParams(
    shouldOutputJson: Boolean,
    responseSchema: LlmResponseSchema = LlmResponseSchema.TRANSLATION,
  ): LlmParams {
    return LlmParams(
      messages =
        listOf(
          LlmParams.Companion.LlmMessage(
            type = LlmParams.Companion.LlmMessageType.TEXT,
            text = "Translate 'hello' to Czech",
          ),
        ),
      shouldOutputJson = shouldOutputJson,
      priority = LlmProviderPriority.HIGH,
      responseSchema = responseSchema,
    )
  }

  private fun createCapturingRestTemplate(
    stopReason: String = "end_turn",
    content: String = """[{"type":"text","text":"result"}]""",
  ): RestTemplate {
    val responseJson =
      """
      {"content":$content,"usage":{"input_tokens":10,"output_tokens":5},"stop_reason":"$stopReason"}
      """.trimIndent()

    val factory =
      ClientHttpRequestFactory { uri, httpMethod ->
        CapturingClientHttpRequest(uri, httpMethod, responseJson) { body ->
          capturedRequestBody = body
        }
      }

    return RestTemplate(factory)
  }

  private class CapturingClientHttpRequest(
    private val uri: URI,
    private val httpMethod: HttpMethod,
    private val responseJson: String,
    private val onBody: (String) -> Unit,
  ) : ClientHttpRequest {
    private val outputStream = ByteArrayOutputStream()
    private val headers = HttpHeaders()

    override fun getMethod() = httpMethod

    override fun getURI() = uri

    override fun getHeaders() = headers

    override fun getBody(): OutputStream = outputStream

    override fun getAttributes(): MutableMap<String, Any> = mutableMapOf()

    override fun execute(): ClientHttpResponse {
      onBody(outputStream.toString(Charsets.UTF_8))
      return StubClientHttpResponse(responseJson)
    }
  }

  private class StubClientHttpResponse(
    private val body: String,
  ) : ClientHttpResponse {
    private val headers =
      HttpHeaders().apply {
        contentType = MediaType.APPLICATION_JSON
      }

    override fun getStatusCode() = HttpStatus.OK

    override fun getHeaders() = headers

    override fun getBody(): InputStream = ByteArrayInputStream(body.toByteArray())

    override fun close() {}

    @Deprecated("Deprecated in Java")
    override fun getStatusText() = "OK"
  }
}
