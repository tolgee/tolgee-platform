package io.tolgee.component.secretsProxy

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProviderInterface
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.service.LlmPropertiesService
import org.springframework.beans.factory.InitializingBean
import org.springframework.stereotype.Component

@Component
class SecretsProxyConfigValidator(
  private val tolgeeProperties: TolgeeProperties,
  private val secretsProxy: SecretsProxy,
  private val llmPropertiesService: LlmPropertiesService,
) : InitializingBean {
  override fun afterPropertiesSet() {
    validateProxy()
    validateMachineTranslation()
    validateLlmProviders()
    validatePrecheck()
  }

  private fun validateProxy() {
    val proxy = tolgeeProperties.secretsProxy
    val secret = proxy.secret
    if (!secretsProxy.enabled) {
      check(secret.isNullOrEmpty()) { "tolgee.secrets-proxy.secret is set but tolgee.secrets-proxy.url is empty" }
      return
    }
    check(secretsProxy.isValidUrl(proxy.url!!)) { "tolgee.secrets-proxy.url is not a valid absolute URL" }
    check(secret != null && secret.length >= MIN_SECRET_LENGTH) {
      "tolgee.secrets-proxy.secret must be at least $MIN_SECRET_LENGTH characters when tolgee.secrets-proxy.url is set"
    }
  }

  private fun validateMachineTranslation() {
    val mt = tolgeeProperties.machineTranslation
    val keyed =
      listOf(
        Triple("deepl", mt.deepl.useSecretsProxy, listOf("auth-key" to mt.deepl.authKey)),
        Triple("google", mt.google.useSecretsProxy, listOf("api-key" to mt.google.apiKey)),
        Triple("azurecognitive", mt.azurecognitive.useSecretsProxy, listOf("auth-key" to mt.azurecognitive.authKey)),
        Triple(
          "aws",
          mt.aws.useSecretsProxy,
          listOf("access-key" to mt.aws.accessKey, "secret-key" to mt.aws.secretKey),
        ),
      )
    for ((name, useProxy, keys) in keyed) {
      if (!useProxy) continue
      val prefix = "tolgee.machine-translation.$name"
      check(secretsProxy.enabled) { "$prefix.use-secrets-proxy is set but tolgee.secrets-proxy.url is empty" }
      for ((key, value) in keys) {
        check(value.isNullOrEmpty()) { "$prefix.$key must be empty when $prefix.use-secrets-proxy is set" }
      }
    }
  }

  private fun validateLlmProviders() {
    if (!secretsProxy.enabled) return
    llmPropertiesService.getMergedProviders().forEach { validateLlmProvider(it) }
  }

  private fun validateLlmProvider(provider: LlmProviderInterface) {
    val apiUrl = provider.apiUrl
    val keyName = provider.apiKey?.let { isKeyName(it) } == true
    if (apiUrl == null || !secretsProxy.matches(apiUrl)) {
      check(!keyName) {
        "tolgee.llm provider '${provider.name}' api-key is a secrets proxy key name " +
          "but api-url does not point to tolgee.secrets-proxy.url"
      }
      return
    }
    check(keyName) {
      "tolgee.llm provider '${provider.name}' api-key must be a secrets proxy key name " +
        "(lowercase letters, digits and at least one '-') when api-url points to tolgee.secrets-proxy.url"
    }
    val route = LLM_ROUTES[provider.type]
    check(route != null && secretsProxy.routeOf(apiUrl) == route) {
      "tolgee.llm provider '${provider.name}' of type ${provider.type} cannot use the secrets proxy route " +
        "'${secretsProxy.routeOf(apiUrl)}'"
    }
  }

  private fun validatePrecheck() {
    tolgeeProperties.secretsProxy.precheck.forEachIndexed { index, entry ->
      val keyName = entry.keyName ?: return@forEachIndexed
      check(isKeyName(keyName)) {
        "tolgee.secrets-proxy.precheck[$index].key-name must be a secrets proxy key name " +
          "(lowercase letters, digits and at least one '-')"
      }
    }
  }

  companion object {
    const val MIN_SECRET_LENGTH = 32
    private val KEY_NAME = Regex("^[a-z0-9-]{1,64}$")
    private val LLM_ROUTES =
      mapOf(
        LlmProviderType.OPENAI to SecretsProxy.ROUTE_OPENAI,
        LlmProviderType.OPENAI_AZURE to SecretsProxy.ROUTE_AZURE_OPENAI,
        LlmProviderType.ANTHROPIC to SecretsProxy.ROUTE_ANTHROPIC,
        LlmProviderType.GOOGLE_AI to SecretsProxy.ROUTE_GOOGLE_AI,
      )

    fun isKeyName(s: String) = KEY_NAME.matches(s) && '-' in s
  }
}
