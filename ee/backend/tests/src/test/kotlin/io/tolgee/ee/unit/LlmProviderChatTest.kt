package io.tolgee.ee.unit

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.ResilientCacheAccessor
import io.tolgee.component.adminMtServiceFilter.AdminMtServiceFilter
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Caches
import io.tolgee.dtos.LlmChatMessage
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmProviderDto
import io.tolgee.ee.component.llm.AnthropicApiService
import io.tolgee.ee.component.llm.GoogleAiApiService
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.ee.component.llm.TolgeeApiService
import io.tolgee.ee.service.LlmProviderResolver
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.exceptions.FailedDependencyException
import io.tolgee.model.LlmProvider
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.service.LlmPropertiesService
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.whenever
import org.springframework.boot.restclient.RestTemplateBuilder
import org.springframework.cache.Cache
import org.springframework.cache.CacheManager
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestTemplate
import java.util.Date

class LlmProviderChatTest {
  private val orgId = 1L
  private val llmPropertiesService = mock<LlmPropertiesService>()
  private val llmProviderRepository = mock<LlmProviderRepository>()
  private val adminMtServiceFilter = mock<AdminMtServiceFilter>()
  private val openaiApiService = spy(OpenaiApiService())
  private val tolgeeProperties = TolgeeProperties().apply { internal.fakeLlmProviders = true }
  private lateinit var service: LlmProviderService

  @BeforeEach
  fun setUp() {
    val cacheManager = mock<CacheManager>()
    val cache = mock<Cache>()
    val currentDateProvider = mock<CurrentDateProvider>()
    val restTemplateBuilder = mock<RestTemplateBuilder>()
    whenever(cacheManager.getCache(Caches.LLM_PROVIDERS)).thenReturn(cache)
    whenever(currentDateProvider.date).thenReturn(Date())
    whenever(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder)
    whenever(restTemplateBuilder.build()).thenReturn(mock<RestTemplate>())
    whenever(llmProviderRepository.getAll(orgId)).thenReturn(emptyList())

    service =
      LlmProviderService(
        llmProviderRepository = llmProviderRepository,
        organizationService = mock(),
        llmPropertiesService = llmPropertiesService,
        openaiApiService = openaiApiService,
        tolgeeApiService = mock<TolgeeApiService>(),
        cacheManager = cacheManager,
        currentDateProvider = currentDateProvider,
        restTemplateBuilder = restTemplateBuilder,
        tolgeeProperties = tolgeeProperties,
        anthropicApiService = AnthropicApiService(),
        googleAiApiService = mock<GoogleAiApiService>(),
        llmProviderResolver = LlmProviderResolver(llmProviderRepository, llmPropertiesService, adminMtServiceFilter),
        urlSecurity = mock(),
        ssrfSafeRequestFactoryProvider = mock(),
        adminMtServiceFilter = adminMtServiceFilter,
        resilientCacheAccessor = ResilientCacheAccessor(),
      )
  }

  @Test
  fun `fake chat returns the fixed answer priced by the provider's token prices`() {
    whenever(llmPropertiesService.getProviders()).thenReturn(
      listOf(
        LlmProperties.LlmProvider(
          name = "gpt",
          type = LlmProviderType.OPENAI,
          model = "gpt-5",
          tokenPriceInCreditsInput = 0.5,
          tokenPriceInCreditsOutput = 1.0,
        ),
      ),
    )

    val result =
      service.callChat(
        orgId,
        "gpt",
        LlmChatParams(
          system = "sys",
          messages = listOf(LlmChatMessage(LlmChatMessage.Role.USER, text = "hi")),
          tools = emptyList(),
        ),
      )

    result.text.assert.isEqualTo("Fake assistant response")
    result.toolCalls.assert.isEmpty()
    result.price.assert.isEqualTo(4150)
    result.providerName.assert.isEqualTo("gpt")
    result.model.assert.isEqualTo("gpt-5")
  }

  @Test
  fun `a failure after deltas were emitted is not retried`() {
    tolgeeProperties.internal.fakeLlmProviders = false
    whenever(llmPropertiesService.getProviders()).thenReturn(
      listOf(LlmProperties.LlmProvider(name = "gpt", type = LlmProviderType.OPENAI)),
    )
    var calls = 0
    doAnswer {
      calls++
      it.getArgument<(String) -> Unit>(3)("Hel")
      throw ResourceAccessException("connection reset")
    }.whenever(openaiApiService).chat(any(), any(), any(), anyOrNull())
    val deltas = mutableListOf<String>()

    assertThatThrownBy { service.callChat(orgId, "gpt", chatParams(), listOf(1, 1)) { deltas += it } }
      .isInstanceOf(FailedDependencyException::class.java)
    calls.assert.isEqualTo(1)
    deltas.assert.isEqualTo(listOf("Hel"))
  }

  private fun chatParams() =
    LlmChatParams(
      system = "sys",
      messages = listOf(LlmChatMessage(LlmChatMessage.Role.USER, text = "hi")),
      tools = emptyList(),
    )

  @Test
  fun `chat providers leave out tolgee and google ai, list org ones first, distinct by name`() {
    whenever(llmPropertiesService.getProviders()).thenReturn(
      listOf(
        LlmProperties.LlmProvider(name = "server-openai", type = LlmProviderType.OPENAI),
        LlmProperties.LlmProvider(name = "shared", type = LlmProviderType.ANTHROPIC),
        LlmProperties.LlmProvider(name = "tolgee", type = LlmProviderType.TOLGEE),
        LlmProperties.LlmProvider(name = "gemini", type = LlmProviderType.GOOGLE_AI),
      ),
    )
    val orgProviders = listOf(orgProvider("shared", LlmProviderType.OPENAI))
    whenever(llmProviderRepository.getAll(orgId)).thenReturn(orgProviders)

    val providers = service.getChatProviders(orgId)

    providers.map { it.name to it.type }.assert.isEqualTo(
      listOf(
        "shared" to LlmProviderType.OPENAI,
        "server-openai" to LlmProviderType.OPENAI,
      ),
    )
  }

  @Test
  fun `chat providers skip org providers when the admin filter says so`() {
    whenever(llmPropertiesService.getProviders()).thenReturn(
      listOf(LlmProperties.LlmProvider(name = "server-openai", type = LlmProviderType.OPENAI)),
    )
    val orgProviders = listOf(orgProvider("org", LlmProviderType.OPENAI))
    whenever(llmProviderRepository.getAll(orgId)).thenReturn(orgProviders)
    whenever(adminMtServiceFilter.shouldSkipOrgLlmProviders(orgId)).thenReturn(true)

    service
      .getChatProviders(orgId)
      .map { it.name }
      .assert
      .isEqualTo(listOf("server-openai"))
  }

  private fun orgProvider(
    name: String,
    type: LlmProviderType,
  ): LlmProvider {
    val entity = mock<LlmProvider>()
    whenever(entity.toDto()).thenReturn(
      LlmProviderDto(
        id = 7,
        name = name,
        type = type,
        priority = null,
        apiKey = null,
        rawApiUrl = null,
        model = null,
        deployment = null,
        format = null,
        reasoningEffort = null,
        tokenPriceInCreditsInput = null,
        tokenPriceInCreditsOutput = null,
        attempts = null,
        maxTokens = 0,
      ),
    )
    return entity
  }
}
