package io.tolgee.security

import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.util.isInAnyIpRange
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

@Component
class ClientIpResolver(
  private val tolgeeProperties: TolgeeProperties,
) {
  fun resolve(request: HttpServletRequest): String? {
    val connection =
      request.getAttribute(OriginalConnection.REQUEST_ATTRIBUTE) as? OriginalConnection
        ?: OriginalConnection.of(request)
    return resolve(connection.peerAddress, connection.forwardedFor)
  }

  fun resolve(
    peerAddress: String?,
    forwardedFor: List<String>,
  ): String? {
    if (peerAddress == null) return null
    val hopsFromClientToPeer = forwardedFor.flatMap { it.split(",") }.map { withoutPort(it.trim()) } + peerAddress
    val lastHopBeforeTrustedProxies = hopsFromClientToPeer.lastOrNull { !isTrustedProxy(it) }
    return lastHopBeforeTrustedProxies ?: hopsFromClientToPeer.first()
  }

  private fun isTrustedProxy(address: String) = isInAnyIpRange(address, tolgeeProperties.trustedProxies)

  /** Some proxies, e.g. Azure Application Gateway, append `ip:port`. */
  private fun withoutPort(address: String): String {
    val match = ADDRESS_WITH_PORT.matchEntire(address) ?: return address
    return match.groupValues.drop(1).first { it.isNotEmpty() }
  }

  private companion object {
    val ADDRESS_WITH_PORT = """(\d+(?:\.\d+){3}):\d+|\[([^]]+)](?::\d+)?""".toRegex()
  }
}
