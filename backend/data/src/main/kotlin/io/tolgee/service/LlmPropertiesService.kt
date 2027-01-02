package io.tolgee.service

import io.tolgee.api.EeSubscriptionProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties.LlmProvider
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties.LlmProviderDefaults
import io.tolgee.exceptions.InvalidStateException
import io.tolgee.model.enums.LlmProviderType
import org.springframework.stereotype.Service

@Service
class LlmPropertiesService(
  private val tolgeeProperties: TolgeeProperties,
  private val eeSubscriptionProvider: EeSubscriptionProvider?,
) {
  private val llmProperties get() = tolgeeProperties.llm

  fun subscriptionActive(): Boolean {
    return eeSubscriptionProvider?.findSubscriptionDto()?.licenseKey != null
  }

  fun isEnabled(): Boolean {
    return llmProperties.enabled ?: getProviders().isNotEmpty()
  }

  fun getFallbackProviderName(providerName: String): String? {
    return llmProperties.fallbacks[providerName]
  }

  fun getDefaultProviderName(): String? {
    val providers = getProviders()
    val configured = resolveConfiguredDefault(providers)
    return configured ?: providers.firstOrNull()?.name
  }

  private fun resolveConfiguredDefault(providers: List<LlmProvider>): String? {
    var current = llmProperties.defaultProvider ?: return null
    val tried = mutableSetOf<String>()
    repeat(MAX_FALLBACK_DEPTH) {
      if (providers.any { it.name == current }) {
        return current
      }
      tried.add(current)
      val fallback = llmProperties.fallbacks[current]
      if (fallback == null || fallback in tried) {
        return null
      }
      current = fallback
    }
    return null
  }

  fun getProviders(): List<LlmProvider> {
    val result = getMergedProviders().toMutableList()
    if (subscriptionActive()) {
      val hasTolgeeConfig = result.find { it.type == LlmProviderType.TOLGEE } != null
      if (!hasTolgeeConfig) {
        result.add(
          LlmProvider(
            type = LlmProviderType.TOLGEE,
            name = "Tolgee",
            apiUrl = eeSubscriptionProvider?.getLicensingUrl() ?: throw InvalidStateException(),
          ),
        )
      }
    }
    return result.filter { it.enabled }
  }

  fun getMergedProviders(): List<LlmProvider> {
    val defaults = llmProperties.providerDefaults
    if (defaults.isEmpty()) {
      return llmProperties.providers.toList()
    }

    val result = mutableListOf<LlmProvider>()
    val matchedDefaultNames = mutableSetOf<String>()

    for (listEntry in llmProperties.providers) {
      val mapEntry = defaults[listEntry.name]
      if (mapEntry != null) {
        matchedDefaultNames.add(listEntry.name)
        result.add(mergeProviderWithDefaults(mapEntry, listEntry))
      } else {
        result.add(listEntry)
      }
    }

    // Add map-only entries not matched by any list entry
    for ((name, mapEntry) in defaults) {
      if (name !in matchedDefaultNames) {
        result.add(mapEntry.toLlmProvider(name))
      }
    }

    return result
  }

  private fun mergeProviderWithDefaults(
    defaults: LlmProviderDefaults,
    listEntry: LlmProvider,
  ): LlmProvider {
    val base = defaults.toLlmProvider(listEntry.name)
    // enabled is always taken from the list entry
    base.enabled = listEntry.enabled
    // Nullable fields: override only if list value is non-null
    listEntry.apiKey?.let { base.apiKey = it }
    listEntry.apiUrl?.let { base.apiUrl = it }
    listEntry.model?.let { base.model = it }
    listEntry.deployment?.let { base.deployment = it }
    listEntry.reasoningEffort?.let { base.reasoningEffort = it }
    listEntry.format?.let { base.format = it }
    listEntry.priority?.let { base.priority = it }
    listEntry.attempts?.let { base.attempts = it }
    listEntry.tokenPriceInCreditsInput?.let { base.tokenPriceInCreditsInput = it }
    listEntry.tokenPriceInCreditsOutput?.let { base.tokenPriceInCreditsOutput = it }
    listEntry.operatedBy?.let { base.operatedBy = it }
    listEntry.hostedIn?.let { base.hostedIn = it }
    // Non-nullable fields: override only if different from Spring default
    if (listEntry.type != LlmProvider.TYPE_DEFAULT) {
      base.type = listEntry.type
    }
    if (listEntry.maxTokens != LlmProvider.MAX_TOKENS_DEFAULT) {
      base.maxTokens = listEntry.maxTokens
    }
    if (listEntry.thinking != LlmProvider.THINKING_DEFAULT) {
      base.thinking = listEntry.thinking
    }
    return base
  }

  companion object {
    const val DEFAULT_PROVIDER_ALIAS = "default"
    private const val MAX_FALLBACK_DEPTH = 10
  }
}
