package io.tolgee.ee.service.eeSubscription.cloudClient

import io.tolgee.component.HttpClient
import io.tolgee.ee.EeProperties
import org.apache.hc.client5.http.config.ConnectionConfig
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder
import org.apache.hc.core5.util.Timeout
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory
import org.springframework.http.converter.xml.JacksonXmlHttpMessageConverter
import org.springframework.web.client.RestTemplate
import java.time.Duration

@Configuration
class TolgeeCloudLicencingClientConfiguration {
  // No SSRF filtering: the licence server is operator configuration and may be on a private address.
  @Bean
  fun tolgeeCloudLicencingClient(eeProperties: EeProperties): TolgeeCloudLicencingClient {
    val connectionManager =
      PoolingHttpClientConnectionManagerBuilder
        .create()
        .useSystemProperties()
        .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(Timeout.ofSeconds(5)).build())
        .build()
    val requestFactory =
      HttpComponentsClientHttpRequestFactory(
        HttpClientBuilder
          .create()
          .setConnectionManager(connectionManager)
          .disableCookieManagement()
          .useSystemProperties()
          .build(),
      ).apply {
        setReadTimeout(Duration.ofMillis(eeProperties.licenseServerResponseTimeoutInMs))
      }
    val restTemplate =
      RestTemplate(requestFactory).apply {
        messageConverters.removeIf { it is JacksonXmlHttpMessageConverter }
      }
    return TolgeeCloudLicencingClient(HttpClient(restTemplate), eeProperties)
  }
}
