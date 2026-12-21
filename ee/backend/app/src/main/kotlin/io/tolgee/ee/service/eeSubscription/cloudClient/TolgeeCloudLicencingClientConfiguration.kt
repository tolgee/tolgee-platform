package io.tolgee.ee.service.eeSubscription.cloudClient

import io.tolgee.component.HttpClient
import io.tolgee.ee.EeProperties
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatusCode
import org.springframework.http.converter.xml.JacksonXmlHttpMessageConverter
import org.springframework.web.client.DefaultResponseErrorHandler
import org.springframework.web.client.RestTemplate
import java.time.Duration

@Configuration
class TolgeeCloudLicencingClientConfiguration {
  @Bean
  fun tolgeeCloudLicencingClient(
    eeProperties: EeProperties,
    ssrfSafeRequestFactoryProvider: SsrfSafeRequestFactoryProvider,
  ): TolgeeCloudLicencingClient {
    val requestFactory =
      ssrfSafeRequestFactoryProvider.create(
        allowLocalAddresses = true,
        connectTimeout = Duration.ofSeconds(5),
        responseTimeout = Duration.ofMillis(eeProperties.licenseServerResponseTimeoutInMs),
        followRedirects = false,
      )
    val restTemplate =
      RestTemplate(requestFactory).apply {
        messageConverters.removeIf { it is JacksonXmlHttpMessageConverter }
        errorHandler =
          object : DefaultResponseErrorHandler() {
            override fun hasError(statusCode: HttpStatusCode): Boolean =
              super.hasError(statusCode) || statusCode.is3xxRedirection
          }
      }
    return TolgeeCloudLicencingClient(HttpClient(restTemplate), eeProperties)
  }
}
