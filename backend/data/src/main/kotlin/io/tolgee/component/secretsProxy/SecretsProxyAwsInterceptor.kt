package io.tolgee.component.secretsProxy

import software.amazon.awssdk.core.interceptor.Context
import software.amazon.awssdk.core.interceptor.ExecutionAttributes
import software.amazon.awssdk.core.interceptor.ExecutionInterceptor
import software.amazon.awssdk.http.SdkHttpRequest

class SecretsProxyAwsInterceptor(
  private val matcher: SecretsProxy,
) : ExecutionInterceptor {
  override fun modifyHttpRequest(
    context: Context.ModifyHttpRequest,
    executionAttributes: ExecutionAttributes,
  ): SdkHttpRequest {
    val request = context.httpRequest()
    if (!matcher.matches(request.getUri().toString())) return request
    return request.toBuilder().putHeader(SecretsProxy.HEADER, matcher.secret).build()
  }
}
