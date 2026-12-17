package io.tolgee.websocket

import io.tolgee.security.ClientIpResolver
import org.springframework.http.server.ServerHttpRequest
import org.springframework.http.server.ServerHttpResponse
import org.springframework.http.server.ServletServerHttpRequest
import org.springframework.stereotype.Component
import org.springframework.web.socket.WebSocketHandler
import org.springframework.web.socket.server.HandshakeInterceptor

@Component
class ClientIpHandshakeInterceptor(
  private val clientIpResolver: ClientIpResolver,
) : HandshakeInterceptor {
  override fun beforeHandshake(
    request: ServerHttpRequest,
    response: ServerHttpResponse,
    wsHandler: WebSocketHandler,
    attributes: MutableMap<String, Any>,
  ): Boolean {
    val clientIp = (request as? ServletServerHttpRequest)?.let { clientIpResolver.resolve(it.servletRequest) }
    clientIp?.let { attributes[CLIENT_IP_ATTRIBUTE] = it }
    return true
  }

  override fun afterHandshake(
    request: ServerHttpRequest,
    response: ServerHttpResponse,
    wsHandler: WebSocketHandler,
    exception: Exception?,
  ) {}

  companion object {
    private const val CLIENT_IP_ATTRIBUTE = "io.tolgee.clientIp"

    fun clientIpFrom(sessionAttributes: Map<String, Any>?): String? =
      sessionAttributes?.get(CLIENT_IP_ATTRIBUTE) as? String
  }
}
