package io.tolgee.unit.secretsProxy

import io.tolgee.component.machineTranslation.providers.AzureCognitiveApiService
import io.tolgee.component.machineTranslation.providers.DeeplApiService
import io.tolgee.component.secretsProxy.SecretsProxy
import io.tolgee.component.secretsProxy.SecretsProxyEndpoints
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.mtServiceConfig.Formality
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestTemplate

class MtDirectRequestTest {
  private val properties = TolgeeProperties()
  private val restTemplate = RestTemplate()
  private val server = MockRestServiceServer.createServer(restTemplate)
  private val proxyTemplate = mock<RestTemplate>()
  private val endpoints = SecretsProxyEndpoints(SecretsProxy(properties), restTemplate, proxyTemplate)

  @Test
  fun `deepl sends the key to deepl`() {
    listOf(
      "pro-key" to "https://api.deepl.com/v2/translate",
      "free-key:fx" to "https://api-free.deepl.com/v2/translate",
    ).forEach { (key, url) ->
      properties.machineTranslation.deepl.authKey = key
      server.reset()
      server
        .expect(requestTo(url))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("Authorization", "DeepL-Auth-Key $key"))
        .andExpect(headerDoesNotExist(SecretsProxy.HEADER))
        .andRespond(withSuccess("""{"translations":[{"text":"Hallo"}]}""", MediaType.APPLICATION_JSON))

      val result =
        DeeplApiService(properties, endpoints)
          .translate("Hello", "en", "de", Formality.DEFAULT)

      assertThat(result).isEqualTo("Hallo")
      server.verify()
    }
    verifyNoInteractions(proxyTemplate)
  }

  @Test
  fun `azure sends the key and region to azure`() {
    properties.machineTranslation.azurecognitive.authKey = "azure-key"
    properties.machineTranslation.azurecognitive.region = "westeurope"
    server
      .expect(requestTo("https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&from=en&to=de"))
      .andExpect(method(HttpMethod.POST))
      .andExpect(header("Ocp-Apim-Subscription-Key", "azure-key"))
      .andExpect(header("Ocp-Apim-Subscription-Region", "westeurope"))
      .andExpect(headerDoesNotExist(SecretsProxy.HEADER))
      .andRespond(withSuccess("""[{"translations":[{"text":"Hallo","to":"de"}]}]""", MediaType.APPLICATION_JSON))

    val result =
      AzureCognitiveApiService(properties, endpoints)
        .translate("Hello", "en", "de")

    assertThat(result).isEqualTo("Hallo")
    server.verify()
    verifyNoInteractions(proxyTemplate)
  }
}
