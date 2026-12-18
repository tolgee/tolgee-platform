package io.tolgee.component.machineTranslation.providers

import com.fasterxml.jackson.annotation.JsonProperty
import io.tolgee.component.secretsProxy.SecretsProxyMatcher
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.model.mtServiceConfig.Formality
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.config.ConfigurableBeanFactory
import org.springframework.context.annotation.Lazy
import org.springframework.context.annotation.Scope
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.util.MultiValueMap
import org.springframework.web.client.RestTemplate
import org.springframework.web.client.postForEntity

@Component
@Scope(value = ConfigurableBeanFactory.SCOPE_SINGLETON)
class DeeplApiService(
  private val tolgeeProperties: TolgeeProperties,
  private val restTemplate: RestTemplate,
  private val secretsProxyMatcher: SecretsProxyMatcher,
  @Lazy @Qualifier("secretsProxyRestTemplate") private val secretsProxyRestTemplate: RestTemplate,
) {
  private val deeplMachineTranslationProperties get() = tolgeeProperties.machineTranslation.deepl
  private val useSecretsProxy get() = deeplMachineTranslationProperties.useSecretsProxy

  fun translate(
    text: String,
    sourceTag: String,
    targetTag: String,
    formality: Formality,
    context: String? = null,
  ): String? {
    val headers = HttpHeaders()
    headers.contentType = MediaType.APPLICATION_FORM_URLENCODED
    if (!useSecretsProxy) {
      headers.set("Authorization", "DeepL-Auth-Key ${deeplMachineTranslationProperties.authKey}")
    }

    val requestBody: MultiValueMap<String, String> = LinkedMultiValueMap()
    // Mandatory parameters
    requestBody.add("text", text)
    requestBody.add("source_lang", sourceTag.uppercase())
    requestBody.add("target_lang", targetTag.uppercase())
    deeplMachineTranslationProperties.optionalParameters?.forEach {
      requestBody.add(it.key, it.value)
    }
    addFormality(requestBody, formality)
    context?.takeIf { it.isNotBlank() }?.let { requestBody.add("context", it) }

    val request = HttpEntity(requestBody, headers)

    val response =
      when {
        useSecretsProxy ->
          secretsProxyRestTemplate.postForEntity<DeeplResponse>(
            secretsProxyMatcher.routeUrl(SecretsProxyMatcher.ROUTE_DEEPL) + "/v2/translate",
            request,
          )
        else -> restTemplate.postForEntity<DeeplResponse>(apiEndpointFromKey(), request)
      }

    return response.body
      ?.translations
      ?.first()
      ?.text
      ?: throw RuntimeException(response.toString())
  }

  private fun addFormality(
    requestBody: MultiValueMap<String, String>,
    formality: Formality,
  ) {
    val deeplFormality =
      when (formality) {
        Formality.FORMAL -> "prefer_more"
        Formality.INFORMAL -> "prefer_less"
        else -> "default"
      }

    return requestBody.add("formality", deeplFormality)
  }

  /**
   * Free API keys are identified by the ':fx' suffix, they also require a different endpoint.
   */
  private fun apiEndpointFromKey(): String {
    if (deeplMachineTranslationProperties.authKey!!.endsWith(":fx")) {
      return "https://api-free.deepl.com/v2/translate"
    }
    return "https://api.deepl.com/v2/translate"
  }

  /**
   * Data structure for mapping the DeepL JSON response objects.
   */
  companion object {
    class DeeplResponse {
      @JsonProperty("translations")
      var translations: List<DeeplTranslation>? = null
    }

    class DeeplTranslation {
      @JsonProperty("detected_source_language")
      var detectedSourceLanguage: String? = null

      @JsonProperty("text")
      var text: String? = null
    }
  }
}
