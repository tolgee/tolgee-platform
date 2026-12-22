package io.tolgee.ee.unit

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.ResilientCacheAccessor
import io.tolgee.component.adminMtServiceFilter.AdminMtServiceFilter
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.constants.Caches
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmProviderDto
import io.tolgee.dtos.PromptResult
import io.tolgee.ee.component.llm.AnthropicApiService
import io.tolgee.ee.component.llm.GoogleAiApiService
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.ee.component.llm.TolgeeApiService
import io.tolgee.ee.service.LlmProviderResolver
import io.tolgee.ee.service.LlmProviderService
import io.tolgee.exceptions.LlmContentFilterException
import io.tolgee.exceptions.LlmProviderNotFoundException
import io.tolgee.exceptions.LlmRateLimitedException
import io.tolgee.model.LlmProvider
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.service.LlmPropertiesService
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.slf4j.LoggerFactory
import org.springframework.boot.restclient.RestTemplateBuilder
import org.springframework.cache.Cache
import org.springframework.cache.CacheManager
import org.springframework.http.HttpStatus
import org.springframework.http.client.ClientHttpRequestFactory
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.client.RestTemplate
import java.util.Date

// The ids keep the old convention for realism; what decides the branch under test is LlmProviderDto.serverConfigured.
private const val SERVER_CONFIGURED_ID = -1L
private const val ORG_LEVEL_ID = 7L
private const val OPPER = "opper"
private const val ACCOUNT_ID = "org-secret"
private const val ERROR_BODY = """{"error":"no balance","org_uuid":"$ACCOUNT_ID","limit_usd":50}"""
private const val INPUT_TOKENS = 10L
private const val OUTPUT_TOKENS = 5L
private const val PRICE_BY_TOKENS = (INPUT_TOKENS * 2 + OUTPUT_TOKENS * 3).toInt() * 100

class LlmProviderServiceTest {
  private lateinit var service: LlmProviderService
  private lateinit var llmPropertiesService: LlmPropertiesService
  private lateinit var llmProviderRepository: LlmProviderRepository
  private lateinit var cacheManager: CacheManager
  private lateinit var cache: Cache
  private lateinit var openaiApiService: OpenaiApiService
  private lateinit var tolgeeProperties: TolgeeProperties
  private lateinit var currentDateProvider: CurrentDateProvider
  private lateinit var restTemplateBuilder: RestTemplateBuilder
  private lateinit var adminMtServiceFilter: AdminMtServiceFilter
  private lateinit var ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider

  private val orgId = 1L

  @BeforeEach
  fun setUp() {
    llmPropertiesService = mock()
    llmProviderRepository = mock()
    cacheManager = mock()
    cache = mock()
    openaiApiService = mock()
    tolgeeProperties = TolgeeProperties().apply { internal.fakeLlmProviders = true }
    currentDateProvider = mock()
    restTemplateBuilder = mock()
    adminMtServiceFilter = mock()
    ssrfSafeRequestFactoryProvider = mock()

    whenever(cacheManager.getCache(Caches.LLM_PROVIDERS)).thenReturn(cache)
    whenever(cache.get(any<String>(), any<Class<*>>())).thenReturn(null)
    whenever(currentDateProvider.date).thenReturn(Date())
    whenever(openaiApiService.defaultAttempts()).thenReturn(listOf(30))
    whenever(llmProviderRepository.getAll(orgId)).thenReturn(emptyList())

    val restTemplate = mock<RestTemplate>()
    whenever(restTemplateBuilder.readTimeout(any())).thenReturn(restTemplateBuilder)
    whenever(restTemplateBuilder.build()).thenReturn(restTemplate)

    val resolver =
      LlmProviderResolver(
        llmProviderRepository = llmProviderRepository,
        llmPropertiesService = llmPropertiesService,
        adminMtServiceFilter = adminMtServiceFilter,
      )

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
        anthropicApiService = mock<AnthropicApiService>(),
        googleAiApiService = mock<GoogleAiApiService>(),
        llmProviderResolver = resolver,
        urlSecurity = mock<UrlSecurity>(),
        ssrfSafeRequestFactoryProvider = ssrfSafeRequestFactoryProvider,
        adminMtServiceFilter = adminMtServiceFilter,
        resilientCacheAccessor = ResilientCacheAccessor(),
      )
  }

  @Test
  fun `an organization-level provider's endpoint goes through the pinning factory`() {
    whenever(
      ssrfSafeRequestFactoryProvider.create(any(), any(), any(), any()),
    ).thenReturn(mock<ClientHttpRequestFactory>())

    service.repeatWithTimeouts(listOf(1), providerDto(apiUrl = "https://llm.example.com")) {}

    verify(ssrfSafeRequestFactoryProvider).create(eq(false), any(), any(), eq(false))
  }

  @Test
  fun `a server-config provider may be private, and still does not follow redirects`() {
    whenever(
      ssrfSafeRequestFactoryProvider.create(any(), any(), any(), any()),
    ).thenReturn(mock<ClientHttpRequestFactory>())

    service.repeatWithTimeouts(listOf(1), providerDto(apiUrl = "http://ollama:11434", serverConfigured = true)) {}

    verify(ssrfSafeRequestFactoryProvider).create(eq(true), any(), any(), eq(false))
  }

  @Test
  fun `a provider with no apiUrl keeps the ordinary template`() {
    service.repeatWithTimeouts(listOf(1), providerDto(apiUrl = null)) {}

    verify(ssrfSafeRequestFactoryProvider, never()).create(any(), any(), any(), any())
  }

  @Test
  fun `provider found on first try - no fallback used`() {
    setupServerProviders("openai")

    val result = service.callProvider(orgId, "openai", createParams())

    assertThat(result.response).contains("openai")
  }

  @Test
  fun `fallback resolves when primary provider not found`() {
    setupServerProviders("anthropic")
    setupFallbacks("openai" to "anthropic")

    val result = service.callProvider(orgId, "openai", createParams())

    assertThat(result.response).contains("anthropic")
  }

  @Test
  fun `chain of length 2 resolves`() {
    setupServerProviders("google-ai")
    setupFallbacks("openai" to "anthropic", "anthropic" to "google-ai")

    val result = service.callProvider(orgId, "openai", createParams())

    assertThat(result.response).contains("google-ai")
  }

  @Test
  fun `throws when no fallback configured`() {
    setupServerProviders()

    assertThatThrownBy {
      service.callProvider(orgId, "openai", createParams())
    }.isInstanceOf(LlmProviderNotFoundException::class.java)
  }

  @Test
  fun `circular fallback chain throws - no infinite loop`() {
    setupServerProviders()
    setupFallbacks("openai" to "anthropic", "anthropic" to "openai")

    assertThatThrownBy {
      service.callProvider(orgId, "openai", createParams())
    }.isInstanceOf(LlmProviderNotFoundException::class.java)
  }

  @Test
  fun `default alias resolves to server default provider`() {
    setupServerProviders("gpt-6", "claude")
    whenever(llmPropertiesService.getDefaultProviderName()).thenReturn("claude")

    val result = service.callProvider(orgId, "default", createParams())

    assertThat(result.response).contains("claude")
  }

  @Test
  fun `real provider named default wins over the alias`() {
    setupServerProviders("default", "gpt-6")
    whenever(llmPropertiesService.getDefaultProviderName()).thenReturn("gpt-6")

    val result = service.callProvider(orgId, "default", createParams())

    assertThat(result.response).contains("default")
  }

  @Test
  fun `default alias throws when no providers exist`() {
    setupServerProviders()

    assertThatThrownBy {
      service.callProvider(orgId, "default", createParams())
    }.isInstanceOf(LlmProviderNotFoundException::class.java)
  }

  @Test
  fun `charges a server Opper call by its cost`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 2.0 to 3.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(210)
  }

  @Test
  fun `charges a server Opper call by its cost when the slot has no token prices`() {
    setupOpper(creditsPerUsd = 1000.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(210)
  }

  @Test
  fun `does not charge a server Opper call that cost nothing`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 2.0 to 3.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0)).isEqualTo(0)
  }

  @Test
  fun `charges a server Opper call by token prices when it reports no cost`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 2.0 to 3.0)
    assertThat(priceOfOpperCall(costInUsd = null)).isEqualTo(PRICE_BY_TOKENS)
  }

  @Test
  fun `charges a server Opper call by token prices when credits per USD is not set`() {
    setupOpper(creditsPerUsd = null, tokenPrices = 2.0 to 3.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(PRICE_BY_TOKENS)
  }

  @Test
  fun `does not charge a server Opper call when no price is configured`() {
    setupOpper(creditsPerUsd = null)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(0)
  }

  @Test
  fun `charges the reported cost even when token prices of 0 declare the model free`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 0.0 to 0.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(210)
  }

  @Test
  fun `warns when a paid server Opper call reports no cost`() {
    listOf(2.0 to 3.0, null).forEach { tokenPrices ->
      setupOpper(creditsPerUsd = 1000.0, tokenPrices = tokenPrices)
      assertThat(warningsOf { priceOfOpperCall(costInUsd = null) }).anyMatch { "reported no cost" in it }
    }
  }

  @Test
  fun `does not warn when a free server Opper call reports no cost`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 0.0 to 0.0)
    assertThat(warningsOf { priceOfOpperCall(costInUsd = null) }).isEmpty()
  }

  @Test
  fun `never charges an organization's own Opper call`() {
    setupOrganizationOpper(creditsPerUsd = 1000.0)
    assertThat(priceOfOpperCall(costInUsd = 0.0021)).isEqualTo(0)
  }

  @Test
  fun `a server Opper slot without token prices consumes credits`() {
    setupOpper(creditsPerUsd = 1000.0)
    assertThat(service.consumesCredits(orgId, OPPER)).isTrue()
  }

  @Test
  fun `a priced server Opper slot consumes credits`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 2.0 to 3.0)
    assertThat(service.consumesCredits(orgId, OPPER)).isTrue()
  }

  @Test
  fun `a server Opper slot with only one token price of 0 consumes credits`() {
    listOf(0.0 to 3.0, 2.0 to 0.0).forEach { tokenPrices ->
      setupOpper(creditsPerUsd = 1000.0, tokenPrices = tokenPrices)
      assertThat(service.consumesCredits(orgId, OPPER)).isTrue()
    }
  }

  @Test
  fun `a free server Opper slot does not consume credits`() {
    setupOpper(creditsPerUsd = 1000.0, tokenPrices = 0.0 to 0.0)
    assertThat(service.consumesCredits(orgId, OPPER)).isFalse()
  }

  @Test
  fun `a server Opper slot does not consume credits when no price is configured`() {
    setupOpper(creditsPerUsd = null)
    assertThat(service.consumesCredits(orgId, OPPER)).isFalse()
  }

  @Test
  fun `hides the error body of a server Opper provider`() {
    setupOpper(creditsPerUsd = 1000.0)

    listOf(HttpStatus.PAYMENT_REQUIRED, HttpStatus.SERVICE_UNAVAILABLE).forEach { status ->
      val exception = callFailingWith(OPPER, status)

      assertThat(exception).isInstanceOfSatisfying(RestClientResponseException::class.java) {
        assertThat(it.statusCode).isEqualTo(status)
        assertThat(it.responseBodyAsString).isEmpty()
      }
      assertThat(exception).hasMessageNotContaining(ACCOUNT_ID).hasNoCause()
    }
  }

  @Test
  fun `hides the body of a rate limit from a server Opper provider`() {
    setupOpper(creditsPerUsd = 1000.0)

    val exception = callFailingWith(OPPER, HttpStatus.TOO_MANY_REQUESTS)

    assertThat(exception).isInstanceOfSatisfying(LlmRateLimitedException::class.java) {
      assertThat(it.params.toString()).contains("429").doesNotContain(ACCOUNT_ID)
    }
  }

  @Test
  fun `suspends a rate limited server Opper slot`() {
    setupOpper(creditsPerUsd = 1000.0)

    callFailingWith(OPPER, HttpStatus.TOO_MANY_REQUESTS)

    verify(cache, atLeastOnce()).put(eq(OPPER), any())
  }

  @Test
  fun `logs the error body it hides`() {
    setupOpper(creditsPerUsd = 1000.0)

    assertThat(warningsOf { callFailingWith(OPPER, HttpStatus.PAYMENT_REQUIRED) }).anyMatch { ACCOUNT_ID in it }
  }

  @Test
  fun `keeps the error body of an organization's Opper provider`() {
    setupOrganizationOpper(creditsPerUsd = 1000.0)

    assertThat(callFailingWith(OPPER, HttpStatus.PAYMENT_REQUIRED)).hasMessageContaining(ACCOUNT_ID)
  }

  @Test
  fun `keeps the error body of other server providers`() {
    setupServerProviders("openai")

    assertThat(callFailingWith("openai", HttpStatus.PAYMENT_REQUIRED)).hasMessageContaining(ACCOUNT_ID)
  }

  @Test
  fun `passes on a content filter refusal from Opper`() {
    setupOpper(creditsPerUsd = 1000.0)
    tolgeeProperties.internal.fakeLlmProviders = false
    whenever(openaiApiService.translate(any(), any(), any())).thenThrow(LlmContentFilterException())

    assertThatThrownBy { service.callProvider(orgId, OPPER, createParams()) }
      .isInstanceOf(LlmContentFilterException::class.java)
  }

  private fun warningsOf(action: () -> Unit): List<String> {
    val logger = LoggerFactory.getLogger(LlmProviderService::class.java) as Logger
    val appender = ListAppender<ILoggingEvent>().apply { start() }
    logger.addAppender(appender)
    try {
      action()
    } finally {
      logger.detachAppender(appender)
    }
    return appender.list.filter { it.level == Level.WARN }.map { it.formattedMessage }
  }

  private fun callFailingWith(
    provider: String,
    status: HttpStatus,
  ): Throwable {
    tolgeeProperties.internal.fakeLlmProviders = false
    val restTemplate = stubLlmRestTemplate(ERROR_BODY, status)
    val error = catchThrowable { restTemplate.getForObject("http://test.com", String::class.java) }
    whenever(openaiApiService.translate(any(), any(), any())).thenThrow(error)
    return catchThrowable { service.callProvider(orgId, provider, createParams()) }
  }

  private fun setupOpper(
    creditsPerUsd: Double?,
    tokenPrices: Pair<Double, Double>? = null,
  ) {
    tolgeeProperties.llm.creditsPerUsd = creditsPerUsd
    whenever(llmPropertiesService.getProviders()).thenReturn(
      listOf(
        LlmProperties.LlmProvider(
          name = OPPER,
          type = LlmProviderType.OPPER,
          tokenPriceInCreditsInput = tokenPrices?.first,
          tokenPriceInCreditsOutput = tokenPrices?.second,
        ),
      ),
    )
  }

  private fun setupOrganizationOpper(creditsPerUsd: Double?) {
    tolgeeProperties.llm.creditsPerUsd = creditsPerUsd
    whenever(llmProviderRepository.getAll(orgId)).thenReturn(
      listOf(LlmProvider(id = ORG_LEVEL_ID, name = OPPER, type = LlmProviderType.OPPER, organization = mock())),
    )
  }

  private fun priceOfOpperCall(costInUsd: Double?): Int {
    tolgeeProperties.internal.fakeLlmProviders = false
    whenever(openaiApiService.translate(any(), any(), any())).thenReturn(
      PromptResult(
        response = "{}",
        usage = PromptResult.Usage(inputTokens = INPUT_TOKENS, outputTokens = OUTPUT_TOKENS),
      ).apply { this.costInUsd = costInUsd },
    )
    return service.callProvider(orgId, OPPER, createParams()).price
  }

  private fun setupServerProviders(vararg names: String) {
    whenever(llmPropertiesService.getProviders()).thenReturn(
      names.map { name ->
        LlmProperties.LlmProvider(
          name = name,
          type = LlmProviderType.OPENAI,
        )
      },
    )
  }

  private fun setupFallbacks(vararg pairs: Pair<String, String>) {
    for ((from, to) in pairs) {
      whenever(llmPropertiesService.getFallbackProviderName(from)).thenReturn(to)
    }
  }

  private fun providerDto(
    apiUrl: String?,
    serverConfigured: Boolean = false,
  ) = LlmProviderDto(
    id = SERVER_CONFIGURED_ID.takeIf { serverConfigured } ?: ORG_LEVEL_ID,
    name = "p",
    type = LlmProviderType.OPENAI,
    priority = null,
    apiKey = null,
    rawApiUrl = apiUrl,
    model = null,
    deployment = null,
    format = null,
    reasoningEffort = null,
    tokenPriceInCreditsInput = null,
    tokenPriceInCreditsOutput = null,
    attempts = null,
    maxTokens = 0,
    serverConfigured = serverConfigured,
  )

  private fun createParams(): LlmParams {
    return LlmParams(
      messages =
        listOf(
          LlmParams.Companion.LlmMessage(
            type = LlmParams.Companion.LlmMessageType.TEXT,
            text = "Translate 'hello' to Czech",
          ),
        ),
      shouldOutputJson = false,
      priority = LlmProviderPriority.HIGH,
    )
  }
}
