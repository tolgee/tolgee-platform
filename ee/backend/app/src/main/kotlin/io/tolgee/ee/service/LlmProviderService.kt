package io.tolgee.ee.service

import io.tolgee.component.CurrentDateProvider
import io.tolgee.component.ResilientCacheAccessor
import io.tolgee.component.adminMtServiceFilter.AdminMtServiceFilter
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.constants.Caches
import io.tolgee.constants.Message
import io.tolgee.dtos.LlmChatParams
import io.tolgee.dtos.LlmChatResult
import io.tolgee.dtos.LlmParams
import io.tolgee.dtos.LlmProviderDto
import io.tolgee.dtos.PromptResult
import io.tolgee.dtos.request.llmProvider.LlmProviderRequest
import io.tolgee.ee.component.llm.AbstractLlmApiService
import io.tolgee.ee.component.llm.AnthropicApiService
import io.tolgee.ee.component.llm.GoogleAiApiService
import io.tolgee.ee.component.llm.OpenaiApiService
import io.tolgee.ee.component.llm.TolgeeApiService
import io.tolgee.exceptions.FailedDependencyException
import io.tolgee.exceptions.InvalidStateException
import io.tolgee.exceptions.LlmProviderNotFoundException
import io.tolgee.exceptions.LlmRateLimitedException
import io.tolgee.exceptions.NotFoundException
import io.tolgee.model.LlmProvider
import io.tolgee.model.enums.LlmProviderPriority
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.repository.LlmProviderRepository
import io.tolgee.service.LlmPropertiesService
import io.tolgee.service.organization.OrganizationService
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.springframework.boot.restclient.RestTemplateBuilder
import org.springframework.cache.Cache
import org.springframework.cache.CacheManager
import org.springframework.cache.set
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestTemplate
import java.time.Duration
import kotlin.math.roundToInt

@Service
class LlmProviderService(
  private val llmProviderRepository: LlmProviderRepository,
  private val organizationService: OrganizationService,
  private val llmPropertiesService: LlmPropertiesService,
  private val openaiApiService: OpenaiApiService,
  private val tolgeeApiService: TolgeeApiService,
  private val cacheManager: CacheManager,
  private val currentDateProvider: CurrentDateProvider,
  private val restTemplateBuilder: RestTemplateBuilder,
  private val tolgeeProperties: TolgeeProperties,
  private val anthropicApiService: AnthropicApiService,
  private val googleAiApiService: GoogleAiApiService,
  private val llmProviderResolver: LlmProviderResolver,
  private val urlSecurity: UrlSecurity,
  private val ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
  private val adminMtServiceFilter: AdminMtServiceFilter,
  private val resilientCacheAccessor: ResilientCacheAccessor,
) {
  private val internalProperties get() = tolgeeProperties.internal
  private val cache: Cache by lazy { cacheManager.getCache(Caches.LLM_PROVIDERS) ?: throw InvalidStateException() }
  private var lastUsedMap: MutableMap<String, Long> = mutableMapOf()

  fun callProvider(
    organizationId: Long,
    provider: String,
    params: LlmParams,
    attempts: List<Int>? = null,
  ): PromptResult {
    val resolvedProvider = llmProviderResolver.resolveProviderName(organizationId, provider)
    return callProviderInternal(organizationId, resolvedProvider, params, attempts)
  }

  private fun callProviderInternal(
    organizationId: Long,
    provider: String,
    params: LlmParams,
    attempts: List<Int>? = null,
  ): PromptResult {
    return callWithFailover(organizationId, provider, params.priority, attempts) { providerService, config, rt ->
      getProviderResponse(providerService, params, config, rt).apply {
        if (price == 0) price = calculatePrice(config, usage)
        providerName = config.name
        model = config.model
      }
    }
  }

  fun callChat(
    organizationId: Long,
    provider: String,
    params: LlmChatParams,
    attempts: List<Int>? = null,
    onTextDelta: ((String) -> Unit)? = null,
  ): LlmChatResult {
    val resolvedProvider = llmProviderResolver.resolveProviderName(organizationId, provider)
    var emitted = false
    val trackedOnTextDelta =
      onTextDelta?.let { delegate ->
        { text: String ->
          emitted = true
          delegate(text)
        }
      }
    return callWithFailover(
      organizationId,
      resolvedProvider,
      params.priority,
      attempts,
    ) { providerService, config, rt ->
      try {
        getChatResponse(providerService, params, config, rt, trackedOnTextDelta)
      } catch (e: Exception) {
        // a retry would stream the answer again after the text the client already shows
        if (emitted) throw FailedDependencyException(Message.LLM_PROVIDER_ERROR, listOf(e.message), e)
        throw e
      }.apply {
        price = calculatePrice(config, usage)
        providerName = config.name
        model = config.model
      }
    }
  }

  fun getChatProviders(organizationId: Long): List<LlmProviderDto> {
    val serverProviders = getAllServerProviders()
    if (adminMtServiceFilter.shouldSkipOrgLlmProviders(organizationId)) return serverProviders.chatCapable()
    return (getAll(organizationId) + serverProviders).chatCapable()
  }

  // an org provider shadows a server provider of the same name (see getProvidersByName), so dedupe before filtering
  private fun List<LlmProviderDto>.chatCapable() =
    distinctBy { it.name }.filter { getProviderService(it.type).supportsChat }

  private fun <T> callWithFailover(
    organizationId: Long,
    provider: String,
    priority: LlmProviderPriority,
    attempts: List<Int>?,
    call: (providerService: AbstractLlmApiService, config: LlmProviderDto, restTemplate: RestTemplate) -> T,
  ): T {
    return repeatWhileProvidersRateLimited(organizationId, provider, priority) { providerConfig ->
      val providerService = getProviderService(providerConfig.type)
      val resolvedAttempts = attempts ?: providerConfig.attempts ?: providerService.defaultAttempts()
      repeatWithTimeouts(resolvedAttempts, providerConfig) { restTemplate ->
        call(providerService, providerConfig, restTemplate)
      }
    }
  }

  fun createProvider(
    organizationId: Long,
    dto: LlmProviderRequest,
  ): LlmProviderDto {
    validateApiUrl(dto.apiUrl)
    val provider =
      LlmProvider(
        name = dto.name,
        type = dto.type,
        priority = dto.priority,
        apiKey = dto.apiKey,
        apiUrl = dto.apiUrl,
        model = dto.model,
        deployment = dto.deployment,
        keepAlive = dto.keepAlive,
        format = dto.format,
        reasoningEffort = dto.reasoningEffort,
        thinking = dto.thinking,
        organization = organizationService.get(organizationId),
      )
    llmProviderRepository.save(provider)
    return provider.toDto()
  }

  @Transactional
  fun updateProvider(
    organizationId: Long,
    providerId: Long,
    dto: LlmProviderRequest,
  ): LlmProviderDto {
    val provider =
      llmProviderRepository.findByIdAndOrganizationId(providerId, organizationId) ?: throw NotFoundException()
    validateApiUrl(dto.apiUrl)
    provider.name = dto.name
    provider.type = dto.type
    provider.priority = dto.priority
    provider.apiKey = dto.apiKey
    provider.apiUrl = dto.apiUrl
    provider.model = dto.model
    provider.deployment = dto.deployment
    provider.keepAlive = dto.keepAlive
    provider.format = dto.format
    provider.reasoningEffort = dto.reasoningEffort
    provider.thinking = dto.thinking
    llmProviderRepository.save(provider)
    return provider.toDto()
  }

  @Transactional
  fun deleteProvider(
    organizationId: Long,
    providerId: Long,
  ) {
    llmProviderRepository.deleteByIdAndOrganizationId(providerId, organizationId)
  }

  fun getAll(organizationId: Long): List<LlmProviderDto> {
    return llmProviderRepository.getAll(organizationId).map { it.toDto() }
  }

  fun getAllServerProviders(): List<LlmProviderDto> {
    return llmPropertiesService.getProviders().mapIndexed { index, llmProvider ->
      llmProvider.toDto(-(index.toLong()) - 1)
    }
  }

  fun <T> repeatWhileProvidersRateLimited(
    organizationId: Long,
    provider: String,
    priority: LlmProviderPriority?,
    callback: (provider: LlmProviderDto) -> T,
  ): T {
    var lastError: Exception? = null
    var retryAt: Long? = null

    repeat(3) {
      val providerConfig = getProviderByName(organizationId, provider, priority)
      try {
        return callback(providerConfig)
      } catch (e: LlmRateLimitedException) {
        retryAt = e.retryAt
        lastError = e
      } catch (e: HttpClientErrorException) {
        if (e.statusCode == HttpStatus.TOO_MANY_REQUESTS) {
          suspendProvider(provider, providerConfig.id)
          lastError = e
        } else {
          throw e
        }
      }
    }
    throw LlmRateLimitedException(
      retryAt = retryAt ?: (currentDateProvider.date.time + RATE_LIMIT_SUSPEND_PERIOD_MS),
      params = lastError?.message?.let { listOf(it) },
      cause = lastError,
    )
  }

  fun <T> repeatWithTimeouts(
    attempts: List<Int>,
    provider: LlmProviderDto,
    callback: (restTemplate: RestTemplate) -> T,
  ): T {
    var lastError: Exception? = null
    for (timeout in attempts) {
      val restTemplate = buildRestTemplate(provider, Duration.ofSeconds(timeout.toLong()))
      try {
        return callback(restTemplate)
      } catch (e: ResourceAccessException) {
        lastError = e
      }
    }
    throw FailedDependencyException(Message.LLM_PROVIDER_ERROR, listOf(lastError!!.message), lastError)
  }

  /**
   * Every provider that names an endpoint goes through the same factory, and the only thing its origin decides is
   * whether a private address is allowed: an organization-level `apiUrl` is user-supplied, so its connection pins
   * DNS, matching what [validateApiUrl] already refuses at create time, while a server-configured one is the
   * operator's own endpoint — routinely a private-network address such as a self-hosted inference server — and
   * was never subject to that check.
   *
   * What neither of them does is follow a redirect. The provider's API key rides in plain headers, and
   * httpclient5 copies those onto the hop — the same reason webhooks and SSO do not follow them. A configured
   * endpoint answers the request it was given; one that answers with a `Location` is not the endpoint that was
   * configured. A provider naming no endpoint at all has nothing to pin and nothing of ours to hand away.
   */
  private fun buildRestTemplate(
    provider: LlmProviderDto,
    timeout: Duration,
  ): RestTemplate {
    val apiUrl = provider.apiUrl
    if (apiUrl.isNullOrBlank()) {
      return restTemplateBuilder.readTimeout(timeout).build()
    }
    return restTemplateBuilder.build().apply {
      requestFactory =
        ssrfSafeRequestFactoryProvider.create(
          allowLocalAddresses = provider.serverConfigured,
          connectTimeout = timeout,
          responseTimeout = timeout,
          followRedirects = false,
        )
    }
  }

  fun getProviderByName(
    organizationId: Long,
    name: String,
    priority: LlmProviderPriority?,
  ): LlmProviderDto {
    val providersOfTheName = getProvidersByName(organizationId, name)

    val providersWithPriority =
      if (providersOfTheName.find { it.priority == priority } != null) {
        providersOfTheName.filter { it.priority == priority }
      } else {
        providersOfTheName
      }

    if (providersWithPriority.isEmpty()) {
      throw LlmProviderNotFoundException(name)
    }

    val providerInfo = resilientCacheAccessor.get(cache, name, ProviderInfo::class.java)
    val providers =
      providersWithPriority.filter {
        if (providerInfo != null) {
          providerInfo.suspendMap.getOrDefault(it.id, 0L) < currentDateProvider.date.time
        } else {
          true
        }
      }

    if (providers.isEmpty() && providerInfo?.suspendMap?.isNotEmpty() == true) {
      val closestUnsuspend = providerInfo.suspendMap.map { (_, time) -> time }.min()
      throw LlmRateLimitedException(closestUnsuspend)
    }

    var lastUsed = lastUsedMap.get(name)
    val lastUsedIndex = providers.indexOfFirst { it.id == lastUsed }
    val newIndex = (lastUsedIndex + 1) % providers.size
    val provider = providers.get(newIndex)
    lastUsedMap.set(name, provider.id)
    return provider
  }

  fun consumesCredits(
    organizationId: Long,
    provider: String,
  ): Boolean {
    val name =
      try {
        llmProviderResolver.resolveProviderName(organizationId, provider)
      } catch (e: LlmProviderNotFoundException) {
        return true
      }
    return getProvidersByName(organizationId, name).any { it.consumesCredits() }
  }

  private fun getProvidersByName(
    organizationId: Long,
    name: String,
  ): List<LlmProviderDto> {
    if (!adminMtServiceFilter.shouldSkipOrgLlmProviders(organizationId)) {
      val customProviders = getAll(organizationId).filter { it.name == name }
      if (customProviders.isNotEmpty()) return customProviders
    }
    return getAllServerProviders().filter { it.name == name }
  }

  fun getProviderResponse(
    providerService: AbstractLlmApiService,
    params: LlmParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
  ): PromptResult {
    if (internalProperties.fakeLlmProviders) {
      return getFakedResponse(config)
    }
    return providerService.translate(params, config, restTemplate)
  }

  private fun getChatResponse(
    providerService: AbstractLlmApiService,
    params: LlmChatParams,
    config: LlmProviderInterface,
    restTemplate: RestTemplate,
    onTextDelta: ((String) -> Unit)?,
  ): LlmChatResult {
    if (internalProperties.fakeLlmProviders) {
      val text = "Fake assistant response"
      onTextDelta?.invoke(text)
      return LlmChatResult(
        text = text,
        toolCalls = emptyList(),
        usage = PromptResult.Usage(inputTokens = 42, outputTokens = 21, cachedTokens = 1),
      )
    }
    return providerService.chat(params, config, restTemplate, onTextDelta)
  }

  fun getProviderService(providerType: LlmProviderType): AbstractLlmApiService {
    return when (providerType) {
      LlmProviderType.OPENAI -> openaiApiService
      LlmProviderType.OPENAI_AZURE -> openaiApiService
      LlmProviderType.TOLGEE -> tolgeeApiService
      LlmProviderType.ANTHROPIC -> anthropicApiService
      LlmProviderType.GOOGLE_AI -> googleAiApiService
    }
  }

  fun calculatePrice(
    providerConfig: LlmProviderDto,
    usage: PromptResult.Usage?,
  ): Int {
    val inputTokens: Long = usage?.inputTokens ?: 0L
    val outputTokens: Long = usage?.outputTokens ?: 0L
    val cachedTokens: Long = usage?.cachedTokens ?: 0L

    val inputPrice = (inputTokens - cachedTokens) * providerConfig.inputTokenPrice
    val outputPrice = (outputTokens) * providerConfig.outputTokenPrice

    val price = inputPrice + outputPrice

    return (price * 100).roundToInt()
  }

  private fun LlmProviderDto.consumesCredits(): Boolean {
    // a TOLGEE provider returns its own price in the response, see callProviderInternal
    if (type == LlmProviderType.TOLGEE) return true
    return inputTokenPrice > 0 || outputTokenPrice > 0
  }

  private val LlmProviderDto.inputTokenPrice: Double get() = tokenPriceInCreditsInput ?: 0.0

  private val LlmProviderDto.outputTokenPrice: Double get() = tokenPriceInCreditsOutput ?: 0.0

  fun suspendProvider(
    name: String,
    providerId: Long,
  ) {
    val providerInfo = resilientCacheAccessor.get(cache, name, ProviderInfo::class.java) ?: ProviderInfo()
    providerInfo.suspendMap.set(providerId, currentDateProvider.date.time + RATE_LIMIT_SUSPEND_PERIOD_MS)
    cache.set(name, providerInfo)
  }

  fun getFakedResponse(config: LlmProviderInterface): PromptResult {
    val json =
      """
      {
        "output": "response from: ${config.name}",
        "contextDescription": "context description from: ${config.name}",
        "issues": []
      }
      """.trimIndent()
    return PromptResult(
      response = json,
      usage = PromptResult.Usage(inputTokens = 42, outputTokens = 21, cachedTokens = 1),
    )
  }

  private fun validateApiUrl(apiUrl: String) {
    if (apiUrl.isNotBlank()) {
      urlSecurity.validateUrl(apiUrl)
    }
  }

  companion object {
    private const val RATE_LIMIT_SUSPEND_PERIOD_MS = 60000L

    data class ProviderInfo(
      var suspendMap: MutableMap<Long, Long> = mutableMapOf(),
    )
  }
}
