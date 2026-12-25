package io.tolgee.component.machineTranslation.providers

import com.fasterxml.jackson.annotation.JsonProperty
import io.tolgee.component.secretsProxy.SecretsProxy
import io.tolgee.component.secretsProxy.SecretsProxyEndpoints
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Scope
import org.springframework.http.HttpEntity
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import org.springframework.web.client.exchange
import java.util.LinkedList

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class AzureCognitiveApiService(
  private val tolgeeProperties: TolgeeProperties,
  private val secretsProxyEndpoints: SecretsProxyEndpoints,
) {
  private val azureCognitiveTranslationProperties get() = tolgeeProperties.machineTranslation.azurecognitive

  fun translate(
    text: String,
    sourceTag: String,
    targetTag: String,
  ): String? {
    val endpoint =
      secretsProxyEndpoints.resolve(
        azureCognitiveTranslationProperties.useSecretsProxy,
        SecretsProxy.ROUTE_AZURE_TRANSLATE,
        { "https://api.cognitive.microsofttranslator.com" },
      ) {
        add("Ocp-Apim-Subscription-Key", azureCognitiveTranslationProperties.authKey)
        // Optional when using a single-service Translator Resource
        azureCognitiveTranslationProperties.region?.let { add("Ocp-Apim-Subscription-Region", it) }
      }
    val headers = endpoint.headers
    headers.contentType = MediaType.APPLICATION_JSON

    val requestBody: List<AzureCognitiveRequest> = listOf(AzureCognitiveRequest(text))
    val request = HttpEntity(requestBody, headers)

    val response: ResponseEntity<LinkedList<AzureCognitiveResponse>> =
      endpoint.restTemplate.exchange(
        "${endpoint.url}/translate?api-version=3.0&from=$sourceTag&to=$targetTag",
        HttpMethod.POST,
        request,
      )

    return response.body
      ?.first()
      ?.translations
      ?.first()
      ?.text
      ?: throw RuntimeException(response.toString())
  }

  /**
   * Data structure for mapping the AzureCognitive JSON response objects.
   */
  companion object {
    class AzureCognitiveRequest(
      text: String,
    ) {
      @JsonProperty("Text")
      var text: String? = text
    }

    class AzureCognitiveResponse {
      var translations: List<AzureCognitiveTranslation>? = null
    }

    class AzureCognitiveTranslation {
      var text: String? = null
      var to: String? = null
    }
  }
}
