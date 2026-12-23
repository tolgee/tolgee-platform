package io.tolgee.component.secretsProxy

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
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
  }

  private fun validateProxy() {
    val proxy = tolgeeProperties.secretsProxy
    val secret = proxy.secret
    if (!secretsProxy.enabled) {
      check(secret.isNullOrEmpty()) { "tolgee.secrets-proxy.secret is set but tolgee.secrets-proxy.url is empty" }
      return
    }
    check(secretsProxy.isValidUrl(proxy.url!!)) {
      "tolgee.secrets-proxy.url must be an absolute http(s) URL without user info, query, fragment or dot segments"
    }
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
    llmPropertiesService
      .getMergedProviders()
      .filter { it.enabled && it.useSecretsProxy }
      .forEach { validateLlmProvider(it) }
  }

  private fun validateLlmProvider(provider: LlmProperties.LlmProvider) {
    val prefix = "tolgee.llm provider '${provider.name}'"
    check(secretsProxy.enabled) { "$prefix has use-secrets-proxy set but tolgee.secrets-proxy.url is empty" }
    check(provider.type in SecretsProxy.LLM_ROUTES) {
      "$prefix of type ${provider.type} cannot use the secrets proxy"
    }
    check(provider.apiUrl.isNullOrEmpty()) { "$prefix api-url must be empty when use-secrets-proxy is set" }
    check(provider.apiKey?.let { isKeyName(it) } == true) {
      "$prefix api-key must be a secrets proxy key name (lowercase letters, digits and at least one '-') " +
        "when use-secrets-proxy is set"
    }
  }

  companion object {
    const val MIN_SECRET_LENGTH = 32
    private val KEY_NAME = Regex("^[a-z0-9-]{1,64}$")

    fun isKeyName(s: String) = KEY_NAME.matches(s) && '-' in s
  }
}
