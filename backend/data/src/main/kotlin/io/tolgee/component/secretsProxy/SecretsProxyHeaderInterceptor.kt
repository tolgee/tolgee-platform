package io.tolgee.component.secretsProxy

import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

class SecretsProxyHeaderInterceptor(
  private val matcher: SecretsProxy,
) : ClientHttpRequestInterceptor {
  override fun intercept(
    request: HttpRequest,
    body: ByteArray,
    execution: ClientHttpRequestExecution,
  ): ClientHttpResponse {
    if (matcher.matches(request.uri.toString())) {
      request.headers.set(SecretsProxy.HEADER, matcher.secret)
    }
    return execution.execute(request, body)
  }
}
