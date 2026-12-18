package io.tolgee.component.secretsProxy

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.service.LlmPropertiesService
import org.springframework.beans.factory.InitializingBean
import org.springframework.stereotype.Component
import java.net.URI
import java.net.URISyntaxException

@Component
class SecretsProxyConfigValidator(
  private val tolgeeProperties: TolgeeProperties,
  private val matcher: SecretsProxyMatcher,
  private val llmPropertiesService: LlmPropertiesService,
) : InitializingBean {
  override fun afterPropertiesSet() {
    val proxy = tolgeeProperties.secretsProxy
    val secret = proxy.secret
    if (matcher.enabled) {
      check(isValidUrl(proxy.url!!)) { "tolgee.secrets-proxy.url is not a valid absolute URL" }
      check(secret != null && secret.length >= MIN_SECRET_LENGTH) {
        "tolgee.secrets-proxy.secret must be at least $MIN_SECRET_LENGTH characters when tolgee.secrets-proxy.url is set"
      }
    } else {
      check(secret.isNullOrEmpty()) { "tolgee.secrets-proxy.secret is set but tolgee.secrets-proxy.url is empty" }
    }
    validateMachineTranslation()
    validateLlmProviders()
    validatePrecheck()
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
      check(matcher.enabled) { "$prefix.use-secrets-proxy is set but tolgee.secrets-proxy.url is empty" }
      for ((key, value) in keys) {
        check(value.isNullOrEmpty()) { "$prefix.$key must be empty when $prefix.use-secrets-proxy is set" }
      }
    }
  }

  private fun validateLlmProviders() {
    llmPropertiesService.getMergedProviders().forEach { provider ->
      val apiUrl = provider.apiUrl ?: return@forEach
      if (!matcher.matches(apiUrl)) return@forEach
      check(provider.apiKey != null && isKeyName(provider.apiKey!!)) {
        "tolgee.llm provider '${provider.name}' api-key must be a secrets proxy key name " +
          "(lowercase letters, digits and at least one '-') when api-url points to tolgee.secrets-proxy.url"
      }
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

    private fun isValidUrl(url: String) =
      try {
        URI(url).let { it.scheme != null && it.host != null }
      } catch (e: URISyntaxException) {
        false
      }

    fun isKeyName(s: String) = KEY_NAME.matches(s) && '-' in s
  }
}
