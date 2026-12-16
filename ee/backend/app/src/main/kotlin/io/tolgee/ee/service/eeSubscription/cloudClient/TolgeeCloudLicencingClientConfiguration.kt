package io.tolgee.ee.service.eeSubscription.cloudClient

import io.tolgee.component.HttpClient
import io.tolgee.ee.EeProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestTemplate
import java.time.Duration

@Configuration
class TolgeeCloudLicencingClientConfiguration {
  /**
   * Not the shared RestTemplate bean: that one has no timeouts. No SSRF filtering either, the licence
   * server is operator configuration and may well be on a private address.
   */
  @Bean
  fun tolgeeCloudLicencingClient(eeProperties: EeProperties): TolgeeCloudLicencingClient {
    val requestFactory =
      SimpleClientHttpRequestFactory().apply {
        setConnectTimeout(Duration.ofMillis(eeProperties.licenseServerConnectTimeoutInMs))
        setReadTimeout(Duration.ofMillis(eeProperties.licenseServerResponseTimeoutInMs))
      }
    return TolgeeCloudLicencingClient(HttpClient(RestTemplate(requestFactory)), eeProperties)
  }
}
