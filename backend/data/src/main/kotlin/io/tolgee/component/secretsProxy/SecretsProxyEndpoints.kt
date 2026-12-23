package io.tolgee.component.secretsProxy

import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Lazy
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.client.RestTemplate

@Component
class SecretsProxyEndpoints(
  private val secretsProxy: SecretsProxy,
  private val restTemplate: RestTemplate,
  @Lazy @Qualifier("secretsProxyRestTemplate") private val secretsProxyRestTemplate: RestTemplate,
) {
  class Endpoint(
    val url: String,
    val restTemplate: RestTemplate,
    val headers: HttpHeaders,
  )

  fun resolve(
    useSecretsProxy: Boolean,
    route: String,
    directUrl: () -> String,
    directKeyHeaders: HttpHeaders.() -> Unit,
  ): Endpoint {
    if (useSecretsProxy) return Endpoint(secretsProxy.routeUrl(route), secretsProxyRestTemplate, HttpHeaders())
    return Endpoint(directUrl(), restTemplate, HttpHeaders().apply(directKeyHeaders))
  }
}
