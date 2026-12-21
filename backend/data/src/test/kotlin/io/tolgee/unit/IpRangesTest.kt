package io.tolgee.unit

import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class IpRangesTest {
  private val properties = TolgeeProperties()

  @Test
  fun `accepts single addresses and CIDR ranges`() {
    properties.authentication.adminAccess.allowedIps = listOf("203.0.113.7", "10.0.0.0/8", "2001:db8::/32")
    assertThatCode { properties.validateProperties() }.doesNotThrowAnyException()
  }

  @Test
  fun `refuses an invalid range and names the property`() {
    listOf("10.0.0.0/33", "10.0.0.0/-1", "vpn.example.com", "").forEach {
      properties.trustedProxies = listOf(it)
      assertThatThrownBy { properties.validateProperties() }.hasMessageContaining("tolgee.trusted-proxies")
    }
    properties.trustedProxies = listOf()
    properties.authentication.adminAccess.allowedIps = listOf("vpn.example.com")
    assertThatThrownBy { properties.validateProperties() }.hasMessageContaining("admin-access.allowed-ips")
  }
}
