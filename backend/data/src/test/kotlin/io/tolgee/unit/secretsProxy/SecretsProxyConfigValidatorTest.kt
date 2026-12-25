package io.tolgee.unit.secretsProxy

import io.tolgee.component.secretsProxy.SecretsProxy
import io.tolgee.component.secretsProxy.SecretsProxyConfigValidator
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.configuration.tolgee.machineTranslation.LlmProperties
import io.tolgee.configuration.tolgee.machineTranslation.MachineTranslationProperties
import io.tolgee.model.enums.LlmProviderType
import io.tolgee.service.LlmPropertiesService
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class SecretsProxyConfigValidatorTest {
  private val secret = "s".repeat(32)
  private var properties = TolgeeProperties()

  @Test
  fun `empty settings pass`() {
    assertThatCode { validate() }.doesNotThrowAnyException()
  }

  @Test
  fun `valid settings pass`() {
    withProxy()
    properties.machineTranslation.deepl.useSecretsProxy = true
    properties.llm.providers.add(
      LlmProperties.LlmProvider(useSecretsProxy = true, apiKey = "openai-high-1"),
    )
    assertThatCode { validate() }.doesNotThrowAnyException()
  }

  @Test
  fun `url without secret fails`() {
    properties.secretsProxy.url = "http://secrets-proxy:8080"
    assertThatThrownBy { validate() }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("tolgee.secrets-proxy.secret")
  }

  @Test
  fun `url with short secret fails`() {
    withProxy()
    properties.secretsProxy.secret = "s".repeat(31)
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.secrets-proxy.secret")
  }

  @Test
  fun `malformed url fails without echoing it`() {
    listOf(
      "not a url",
      "secrets-proxy:8080/x",
      "http:///x",
      "ftp://secrets-proxy:8080",
      "http://secrets-proxy:8080?tenant=1",
      "http://secrets-proxy:8080#x",
      "http://user:pw@secrets-proxy:8080",
      "http://secrets-proxy:8080/a/../b",
    ).forEach {
      properties = TolgeeProperties()
      withProxy()
      properties.secretsProxy.url = it
      assertThatThrownBy { validate() }
        .hasMessageContaining("tolgee.secrets-proxy.url")
        .hasMessageNotContaining(it)
    }
  }

  @Test
  fun `secret without url fails`() {
    properties.secretsProxy.secret = secret
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.secrets-proxy.url")
  }

  @Test
  fun `use-secrets-proxy with empty url fails naming the url property`() {
    properties.machineTranslation.google.useSecretsProxy = true
    assertThatThrownBy { validate() }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("tolgee.secrets-proxy.url")
  }

  @Test
  fun `use-secrets-proxy with a key fails for every provider`() {
    val setters =
      listOf<(MachineTranslationProperties) -> Unit>(
        {
          it.deepl.useSecretsProxy = true
          it.deepl.authKey = "k"
        },
        {
          it.google.useSecretsProxy = true
          it.google.apiKey = "k"
        },
        {
          it.azurecognitive.useSecretsProxy = true
          it.azurecognitive.authKey = "k"
        },
        {
          it.aws.useSecretsProxy = true
          it.aws.accessKey = "k"
        },
        {
          it.aws.useSecretsProxy = true
          it.aws.secretKey = "k"
        },
      )
    setters.forEach { set ->
      properties = TolgeeProperties()
      withProxy()
      set(properties.machineTranslation)
      assertThatThrownBy { validate() }.hasMessageContaining("use-secrets-proxy")
    }
  }

  @Test
  fun `llm provider on the proxy with a real key fails`() {
    withProxy()
    properties.llm.providers.add(LlmProperties.LlmProvider(name = "gpt", useSecretsProxy = true, apiKey = "sk-ABC123"))
    assertThatThrownBy { validate() }
      .hasMessageContaining("tolgee.llm provider 'gpt' api-key")
      .hasMessageNotContaining("sk-ABC123")
  }

  @Test
  fun `llm provider on the proxy with an api-url fails`() {
    withProxy()
    properties.llm.providers.add(
      LlmProperties.LlmProvider(
        name = "gpt",
        useSecretsProxy = true,
        apiUrl = "https://api.openai.com",
        apiKey = "openai-high-1",
      ),
    )
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.llm provider 'gpt' api-url must be empty")
  }

  @Test
  fun `llm provider on the proxy without proxy url fails`() {
    properties.llm.providers.add(LlmProperties.LlmProvider(name = "gpt", useSecretsProxy = true, apiKey = "openai-1"))
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.secrets-proxy.url is empty")
  }

  @Test
  fun `use-secrets-proxy from provider-defaults is checked`() {
    withProxy()
    properties.llm.providerDefaults["gpt"] = LlmProperties.LlmProviderDefaults(useSecretsProxy = true)
    properties.llm.providers.add(LlmProperties.LlmProvider(name = "gpt", apiKey = "sk-ABC123"))
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.llm provider 'gpt' api-key")
  }

  @Test
  fun `provider-defaults only entry on the proxy with a real key fails`() {
    withProxy()
    properties.llm.providerDefaults["gpt"] =
      LlmProperties.LlmProviderDefaults(useSecretsProxy = true, apiKey = "sk-ABC123")
    assertThatThrownBy { validate() }.hasMessageContaining("tolgee.llm provider 'gpt' api-key")
  }

  @Test
  fun `llm provider of a type without a proxy route fails`() {
    withProxy()
    properties.llm.providers.add(
      LlmProperties.LlmProvider(name = "p", type = LlmProviderType.TOLGEE, useSecretsProxy = true, apiKey = "key-1"),
    )
    assertThatThrownBy { validate() }
      .hasMessageContaining("tolgee.llm provider 'p' of type TOLGEE")
      .hasMessageNotContaining("key-1")
  }

  @Test
  fun `llm provider on the proxy passes for every supported type`() {
    withProxy()
    SecretsProxy.LLM_ROUTES.keys.forEach { type ->
      properties.llm.providers.add(LlmProperties.LlmProvider(type = type, useSecretsProxy = true, apiKey = "key-1"))
    }
    assertThatCode { validate() }.doesNotThrowAnyException()
  }

  @Test
  fun `direct llm provider is not checked`() {
    withProxy()
    properties.llm.providers.add(LlmProperties.LlmProvider(apiUrl = "https://api.openai.com", apiKey = "sk-ABC123"))
    properties.llm.providers.add(LlmProperties.LlmProvider(apiUrl = "http://localhost:1234", apiKey = "lm-studio"))
    assertThatCode { validate() }.doesNotThrowAnyException()
  }

  @Test
  fun `disabled llm provider is not checked`() {
    withProxy()
    properties.llm.providers.add(LlmProperties.LlmProvider(useSecretsProxy = true, apiKey = null, enabled = false))
    assertThatCode { validate() }.doesNotThrowAnyException()
  }

  @Test
  fun `isKeyName`() {
    assertThat(SecretsProxyConfigValidator.isKeyName("openai-high-1")).isTrue()
    assertThat(SecretsProxyConfigValidator.isKeyName("openai")).isFalse()
    assertThat(SecretsProxyConfigValidator.isKeyName("Openai-1")).isFalse()
    assertThat(SecretsProxyConfigValidator.isKeyName("a-" + "b".repeat(63))).isFalse()
    assertThat(SecretsProxyConfigValidator.isKeyName("sk-proj_abc")).isFalse()
  }

  private fun validate() =
    SecretsProxyConfigValidator(
      properties,
      SecretsProxy(properties),
      LlmPropertiesService(properties, null),
    ).afterPropertiesSet()

  private fun withProxy() {
    properties.secretsProxy.url = "http://secrets-proxy:8080"
    properties.secretsProxy.secret = secret
  }
}
