package io.tolgee.security

import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ClientIpResolverTest {
  private val properties = TolgeeProperties()
  private val resolver = ClientIpResolver(properties)

  private fun clientIp(
    peer: String?,
    vararg forwardedFor: String,
  ) = resolver.resolve(peer, forwardedFor.toList())

  private fun trustProxies(vararg ranges: String) {
    properties.trustedProxies = ranges.toList()
  }

  @Test
  fun `does not use the header when the peer is unknown`() {
    assertThat(clientIp(null, "203.0.113.7")).isNull()
  }

  @Test
  fun `uses the last address when the header is sent repeatedly`() {
    trustProxies("10.20.0.0/16")
    assertThat(clientIp("10.20.4.0", "203.0.113.7", "198.51.100.1")).isEqualTo("198.51.100.1")
  }

  @Test
  fun `walks through a chain of trusted proxies`() {
    trustProxies("10.20.0.0/16", "192.0.2.5")
    assertThat(clientIp("10.20.4.0", "203.0.113.7, 198.51.100.1, 192.0.2.5")).isEqualTo("198.51.100.1")
  }

  @Test
  fun `accepts entries with a port`() {
    trustProxies("10.20.0.0/16")
    assertThat(clientIp("10.20.4.0", "203.0.113.7:51234")).isEqualTo("203.0.113.7")
    assertThat(clientIp("10.20.4.0", "[2001:db8::1]:443")).isEqualTo("2001:db8::1")
    assertThat(clientIp("10.20.4.0", "2001:db8::1")).isEqualTo("2001:db8::1")
  }

  @Test
  fun `does not skip over an unparsable entry`() {
    trustProxies("10.20.0.0/16")
    assertThat(clientIp("10.20.4.0", "203.0.113.7, unknown")).isEqualTo("unknown")
  }
}
