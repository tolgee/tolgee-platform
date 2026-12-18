package io.tolgee.ee.secretsProxy

import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PromptTestData
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.request.llmProvider.LlmProviderRequest
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.fixtures.FakeSecretsProxy
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.testing.AuthorizedControllerTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource

class LlmThroughSecretsProxyTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var llmProviderService: LlmProviderService

  @Autowired
  lateinit var llmProviderRepository: LlmProviderRepository

  private lateinit var testData: PromptTestData

  @BeforeEach
  fun setup() {
    fake.reset()
    other.reset()
    testData = PromptTestData()
    testDataService.saveTestData(testData.root)
    llmProperties.enabled = true
    internalProperties.fakeLlmProviders = false
    this.userAccount = testData.organizationOwner.self
  }

  @AfterEach
  fun cleanup() {
    llmProperties.providers = mutableListOf()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `openai, azure, anthropic, google-ai each send name and secret`() {
    fake.respond("/openai/v1/chat/completions", 200, OPENAI_RESPONSE)
    fake.respond("/azure-openai/openai/deployments/dep1/chat/completions", 200, OPENAI_RESPONSE)
    fake.respond("/anthropic/v1/messages", 200, ANTHROPIC_RESPONSE)
    fake.respond("/google-ai/v1beta/models/gemini-2.0-flash:generateContent", 200, GOOGLE_RESPONSE)
    llmProperties.providers =
      mutableListOf(
        provider("p-openai", LlmProviderType.OPENAI, "openai", "openai-high-1"),
        provider("p-azure", LlmProviderType.OPENAI_AZURE, "azure-openai", "azure-openai-1", deployment = "dep1"),
        provider("p-anthropic", LlmProviderType.ANTHROPIC, "anthropic", "anthropic-high-1"),
        provider("p-google", LlmProviderType.GOOGLE_AI, "google-ai", "google-ai-1", model = "gemini-2.0-flash"),
      )

    listOf("p-openai", "p-azure", "p-anthropic", "p-google").forEach {
      assertThat(call(it)).isEqualTo("Ahoj svet")
    }

    val (openai, azure, anthropic, google) = fake.requests
    assertThat(openai.method).isEqualTo("POST")
    assertThat(openai.path).isEqualTo("/openai/v1/chat/completions")
    assertThat(openai.query).isNull()
    assertThat(openai.headers["authorization"]).isEqualTo("Bearer openai-high-1")
    assertThat(azure.path).isEqualTo("/azure-openai/openai/deployments/dep1/chat/completions")
    assertThat(azure.query).isEqualTo("api-version=2025-01-01-preview")
    assertThat(azure.headers["api-key"]).isEqualTo("azure-openai-1")
    assertThat(anthropic.path).isEqualTo("/anthropic/v1/messages")
    assertThat(anthropic.query).isNull()
    assertThat(anthropic.headers["x-api-key"]).isEqualTo("anthropic-high-1")
    assertThat(anthropic.headers["anthropic-version"]).isEqualTo("2023-06-01")
    assertThat(google.method).isEqualTo("POST")
    assertThat(google.path).isEqualTo("/google-ai/v1beta/models/gemini-2.0-flash:generateContent")
    assertThat(google.headers["x-goog-api-key"]).isEqualTo("google-ai-1")
    fake.requests.forEach { assertThat(it.headers[SECRET_HEADER.lowercase()]).isEqualTo(SECRET) }
  }

  @Test
  fun `google-ai proxied request has no key query param`() {
    fake.respond("/google-ai/v1beta/models/gemini-2.0-flash:generateContent", 200, GOOGLE_RESPONSE)
    llmProperties.providers =
      mutableListOf(
        provider("p-google", LlmProviderType.GOOGLE_AI, "google-ai", "google-ai-1", model = "gemini-2.0-flash"),
      )

    call("p-google")

    val request = fake.requests.single()
    assertThat(request.query).isNull()
    assertThat(request.headers).doesNotContainKey("api-key")
  }

  @Test
  fun `google-ai direct request keeps the key in the query and api-key header`() {
    other.respond("/v1beta/models/gemini-2.0-flash:generateContent", 200, GOOGLE_RESPONSE)
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          name = "p-google-direct",
          type = LlmProviderType.GOOGLE_AI,
          apiUrl = other.url(),
          apiKey = "AIzaDirectKey",
          model = "gemini-2.0-flash",
        ),
      )

    assertThat(call("p-google-direct")).isEqualTo("Ahoj svet")

    val request = other.requests.single()
    assertThat(request.query).isEqualTo("key=AIzaDirectKey")
    assertThat(request.headers["api-key"]).isEqualTo("AIzaDirectKey")
    assertThat(request.headers).doesNotContainKeys("x-goog-api-key", SECRET_HEADER.lowercase())
    assertThat(fake.requests).isEmpty()
  }

  @Test
  fun `secret not sent to a lookalike host`() {
    other.respond("/openai/v1/chat/completions", 200, OPENAI_RESPONSE)
    llmProperties.providers =
      mutableListOf(
        LlmProperties.LlmProvider(
          name = "p-lookalike",
          type = LlmProviderType.OPENAI,
          apiUrl = "${other.url()}/openai",
          apiKey = "openai-high-1",
        ),
      )

    call("p-lookalike")

    assertThat(other.requests.single().headers).doesNotContainKey(SECRET_HEADER.lowercase())
    assertThat(fake.requests).isEmpty()
  }

  @Test
  fun `org provider cannot be created or updated to point at the proxy`() {
    val url = "${fake.url()}/openai"
    performAuthPost(
      "/v2/organizations/${testData.organization.self.id}/llm-providers",
      LlmProviderRequest(name = "evil", type = LlmProviderType.OPENAI, apiUrl = url),
    ).andIsBadRequest.andHasErrorMessage(Message.URL_NOT_VALID)
    performAuthPut(
      "/v2/organizations/${testData.organization.self.id}/llm-providers/${testData.llmProvider.self.id}",
      LlmProviderRequest(name = "organization-provider", type = LlmProviderType.OPENAI, apiUrl = url),
    ).andIsBadRequest.andHasErrorMessage(Message.URL_NOT_VALID)
  }

  @Test
  fun `org provider already pointing at the proxy never gets the secret`() {
    fake.respond("/openai/v1/chat/completions", 200, OPENAI_RESPONSE)
    val orgProvider = llmProviderRepository.findById(testData.llmProvider.self.id).get()
    orgProvider.apiUrl = "${fake.url()}/openai"
    orgProvider.apiKey = "openai-high-1"
    llmProviderRepository.save(orgProvider)

    call("organization-provider")

    assertThat(fake.requests.single().headers).doesNotContainKey(SECRET_HEADER.lowercase())
  }

  @Test
  fun `429 on one entry suspends it and uses the next`() {
    fake.respond("/openai/v1/chat/completions", 200, OPENAI_RESPONSE)
    fake.respondIfHeaderContains("/openai/v1/chat/completions", "openai-low-1", 429, """{"error":"slow down"}""")
    llmProperties.providers =
      mutableListOf(
        provider("p-rotation", LlmProviderType.OPENAI, "openai", "openai-low-1", LlmProviderPriority.LOW),
        provider("p-rotation", LlmProviderType.OPENAI, "openai", "openai-low-2", LlmProviderPriority.LOW),
      )

    assertThat(call("p-rotation", LlmProviderPriority.LOW)).isEqualTo("Ahoj svet")
    assertThat(call("p-rotation", LlmProviderPriority.LOW)).isEqualTo("Ahoj svet")

    assertThat(fake.requests.map { it.headers["authorization"] }).containsExactly(
      "Bearer openai-low-1",
      "Bearer openai-low-2",
      "Bearer openai-low-2",
    )
  }

  private fun call(
    name: String,
    priority: LlmProviderPriority = LlmProviderPriority.HIGH,
  ) = llmProviderService
    .callProvider(
      testData.organization.self.id,
      name,
      LlmParams(
        listOf(LlmParams.Companion.LlmMessage(LlmParams.Companion.LlmMessageType.TEXT, "Hello")),
        shouldOutputJson = false,
        priority = priority,
      ),
    ).response

  private fun provider(
    name: String,
    type: LlmProviderType,
    route: String,
    keyName: String,
    priority: LlmProviderPriority? = null,
    deployment: String? = null,
    model: String? = null,
  ) = LlmProperties.LlmProvider(
    name = name,
    type = type,
    apiUrl = "${fake.url()}/$route",
    apiKey = keyName,
    priority = priority,
    deployment = deployment,
    model = model,
  )

  companion object {
    private const val SECRET = "llm-proxy-secret-llm-proxy-secret-0123456789"
    private const val SECRET_HEADER = SecretsProxyMatcher.HEADER
    private val fake = FakeSecretsProxy()
    private val other = FakeSecretsProxy(enforceRoutes = false)

    private const val OPENAI_RESPONSE =
      """{"choices":[{"message":{"role":"assistant","content":"Ahoj svet"}}],
      "usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}"""
    private const val ANTHROPIC_RESPONSE =
      """{"content":[{"type":"text","text":"Ahoj svet"}],"usage":{"input_tokens":10,"output_tokens":5}}"""
    private const val GOOGLE_RESPONSE =
      """{"candidates":[{"content":{"parts":[{"text":"Ahoj svet"}]}}],
      "usageMetadata":{"promptTokenCount":10,"candidatesTokenCount":5}}"""

    @JvmStatic
    @DynamicPropertySource
    fun properties(registry: DynamicPropertyRegistry) {
      registry.add("tolgee.secrets-proxy.url") { fake.url() }
      registry.add("tolgee.secrets-proxy.secret") { SECRET }
      registry.add("tolgee.cache.enabled") { "true" }
    }

    @JvmStatic
    @AfterAll
    fun stop() {
      fake.close()
      other.close()
    }
  }
}
