package io.tolgee.component.secretsProxy

import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

class SecretsProxyHeaderInterceptor(
  private val secretsProxy: SecretsProxy,
) : ClientHttpRequestInterceptor {
  override fun intercept(
    request: HttpRequest,
    body: ByteArray,
    execution: ClientHttpRequestExecution,
  ): ClientHttpResponse {
    if (secretsProxy.matches(request.uri.toString())) {
      request.headers.set(SecretsProxy.HEADER, secretsProxy.secret)
    }
    return execution.execute(request, body)
  }
}
