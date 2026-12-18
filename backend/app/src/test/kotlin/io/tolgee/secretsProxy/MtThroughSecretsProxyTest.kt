package io.tolgee.secretsProxy

import com.google.cloud.translate.Translate
import io.tolgee.MtServicesConfiguration
import io.tolgee.component.machineTranslation.providers.AwsMtValueProvider
import io.tolgee.component.machineTranslation.providers.AzureCognitiveTranslationProvider
import io.tolgee.component.machineTranslation.providers.DeeplTranslationProvider
import io.tolgee.component.machineTranslation.providers.GoogleTranslationProvider
import io.tolgee.component.machineTranslation.providers.ProviderTranslateParams
import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.fixtures.FakeSecretsProxy
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.AbstractControllerTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.client.HttpClientErrorException

@SpringBootTest
@AutoConfigureMockMvc
class MtThroughSecretsProxyTest : AbstractControllerTest() {
  @Autowired
  lateinit var deepl: DeeplTranslationProvider

  @Autowired
  lateinit var azure: AzureCognitiveTranslationProvider

  @Autowired
  lateinit var google: GoogleTranslationProvider

  @Autowired
  lateinit var aws: AwsMtValueProvider

  @Autowired
  lateinit var secretsProxyMatcher: SecretsProxyMatcher

  @BeforeEach
  fun clear() {
    fake.reset()
  }

  @Test
  fun `deepl translates through proxy`() {
    assertThat(translate(deepl)).isEqualTo("Translated with DeepL")
    val request = fake.requests.single()
    assertThat(request.path).isEqualTo("/deepl/v2/translate")
    assertThat(request.headers[SECRET_HEADER]).isEqualTo(SECRET)
    assertThat(request.headers).doesNotContainKey("authorization")
  }

  @Test
  fun `azure translates through proxy`() {
    assertThat(translate(azure)).isEqualTo("Translated with Azure")
    val request = fake.requests.single()
    assertThat(request.path).isEqualTo("/azure-translate/translate")
    assertThat(request.query).isEqualTo("api-version=3.0&from=EN&to=DE")
    assertThat(request.headers[SECRET_HEADER]).isEqualTo(SECRET)
    assertThat(request.headers.keys.filter { it.startsWith("ocp-apim") }).isEmpty()
  }

  @Test
  fun `google translates through proxy`() {
    assertThat(translate(google)).isEqualTo("Translated with Google")
    val request = fake.requests.single()
    assertThat(request.method).isEqualTo("GET")
    assertThat(request.query!!.split("&").map { it.substringBefore("=") }).containsExactlyInAnyOrder(
      "format",
      "q",
      "source",
      "target",
    )
    assertThat(request.path).endsWith("/language/translate/v2")
    assertThat(request.headers[SECRET_HEADER]).isEqualTo(SECRET)
  }

  @Test
  fun `google never sends a default api key to the proxy`() {
    System.setProperty("GOOGLE_API_KEY", "real-key-from-host")
    try {
      MtServicesConfiguration(tolgeeProperties, secretsProxyMatcher)
        .getGoogleTranslationService()!!
        .translate("Hello", Translate.TranslateOption.targetLanguage("de"))
    } finally {
      System.clearProperty("GOOGLE_API_KEY")
    }
    val request = fake.requests.single()
    assertThat(request.query).doesNotContain("key=")
    assertThat(request.toString()).doesNotContain("real-key-from-host")
  }

  @Test
  fun `explicit enabled false keeps aws disabled with the proxy flag`() {
    awsMachineTranslationProperties.enabled = false
    try {
      assertThat(aws.isEnabled).isFalse()
    } finally {
      awsMachineTranslationProperties.enabled = null
    }
  }

  @Test
  fun `aws translates through proxy`() {
    assertThat(translate(aws)).isEqualTo("Translated with AWS")
    val request = fake.requests.single()
    assertThat(request.path).isEqualTo("/aws-translate/")
    assertThat(request.headers["x-amz-target"]).isEqualTo("AWSShineFrontendService_20170701.TranslateText")
    assertThat(request.headers).doesNotContainKey("authorization")
    assertThat(request.headers[SECRET_HEADER]).isEqualTo(SECRET)
  }

  @Test
  fun `proxied providers show enabled with no key`() {
    performGet("/v2/public/machine-translation-providers").andIsOk.andAssertThatJson {
      node("DEEPL").isPresent
      node("GOOGLE").isPresent
      node("AZURE").isPresent
      node("AWS").isPresent
    }
  }

  @Test
  fun `fake proxy 429 surfaces as today's provider error`() {
    fake.respond("/deepl/v2/translate", 429, """{"message":"Too many requests"}""")
    assertThatThrownBy { translate(deepl) }
      .isInstanceOf(HttpClientErrorException.TooManyRequests::class.java)
      .hasMessageContaining("429")
      .hasMessageContaining("Too many requests")
  }

  private fun translate(provider: io.tolgee.component.machineTranslation.MtValueProvider) =
    provider
      .translate(
        ProviderTranslateParams(
          text = "Hello",
          textRaw = "Hello",
          keyName = "k",
          sourceLanguageTag = "en",
          targetLanguageTag = "de",
          isBatch = false,
        ),
      ).translated

  companion object {
    private const val SECRET = "01234567890123456789012345678901"
    private const val SECRET_HEADER = "x-tolgee-proxy-secret"
    private val fake = FakeSecretsProxy()

    @JvmStatic
    @DynamicPropertySource
    fun properties(registry: DynamicPropertyRegistry) {
      registry.add("tolgee.secrets-proxy.url") { fake.url() }
      registry.add("tolgee.secrets-proxy.secret") { SECRET }
      listOf("deepl", "google", "azurecognitive", "aws").forEach {
        registry.add("tolgee.machine-translation.$it.use-secrets-proxy") { "true" }
      }
    }

    @JvmStatic
    @AfterAll
    fun stop() = fake.close()
  }
}
