package io.tolgee.unit

import io.tolgee.component.FrontendUrlProvider
import io.tolgee.configuration.tolgee.AuthenticationProperties
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.service.security.passkey.PasskeyRelyingParty
import io.tolgee.service.security.passkey.PasskeyRelyingPartyProvider
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class PasskeyRelyingPartyProviderTest {
  @Test
  fun `https host becomes the rp id and origin`() {
    find("https://app.tolgee.io").assert.isEqualTo(
      PasskeyRelyingParty(id = "app.tolgee.io", origin = "https://app.tolgee.io"),
    )
  }

  @Test
  fun `port is kept in the origin but not in the rp id`() {
    find("https://tolgee.example.com:8443").assert.isEqualTo(
      PasskeyRelyingParty(id = "tolgee.example.com", origin = "https://tolgee.example.com:8443"),
    )
  }

  @Test
  fun `default port is dropped from the origin`() {
    find("https://app.example.com:443").assert.isEqualTo(
      PasskeyRelyingParty(id = "app.example.com", origin = "https://app.example.com"),
    )
    find("http://localhost:80").assert.isEqualTo(
      PasskeyRelyingParty(id = "localhost", origin = "http://localhost"),
    )
  }

  @Test
  fun `default port of the other scheme is kept`() {
    find("https://app.example.com:80").assert.isEqualTo(
      PasskeyRelyingParty(id = "app.example.com", origin = "https://app.example.com:80"),
    )
  }

  @Test
  fun `path is dropped`() {
    find("https://tolgee.example.com/some/path/").assert.isEqualTo(
      PasskeyRelyingParty(id = "tolgee.example.com", origin = "https://tolgee.example.com"),
    )
  }

  @Test
  fun `scheme and host are lowercased`() {
    find("HTTPS://Tolgee.Example.COM").assert.isEqualTo(
      PasskeyRelyingParty(id = "tolgee.example.com", origin = "https://tolgee.example.com"),
    )
  }

  @Test
  fun `http is allowed for localhost`() {
    find("http://localhost:8202").assert.isEqualTo(
      PasskeyRelyingParty(id = "localhost", origin = "http://localhost:8202"),
    )
  }

  @Test
  fun `http is rejected for other hosts`() {
    find("http://tolgee.example.com").assert.isNull()
  }

  @Test
  fun `ipv4 host is rejected`() {
    find("https://192.168.1.10").assert.isNull()
    find("http://127.0.0.1:8202").assert.isNull()
  }

  @Test
  fun `ipv6 host is rejected`() {
    find("https://[2001:db8::1]").assert.isNull()
    find("http://[::1]:8202").assert.isNull()
  }

  @Test
  fun `invalid url is rejected`() {
    find("https://exa mple.com").assert.isNull()
    find("not a url").assert.isNull()
  }

  @Test
  fun `non-http scheme is rejected`() {
    find("ftp://tolgee.example.com").assert.isNull()
  }

  @Test
  fun `missing front end url disables passkeys`() {
    find(null).assert.isNull()
    find("  ").assert.isNull()
  }

  @Test
  fun `disabled authentication disables passkeys`() {
    find("https://app.tolgee.io", AuthenticationProperties(enabled = false)).assert.isNull()
  }

  @Test
  fun `disabled native authentication disables passkeys`() {
    find("https://app.tolgee.io", AuthenticationProperties(nativeEnabled = false)).assert.isNull()
  }

  private fun find(
    frontEndUrl: String?,
    authentication: AuthenticationProperties = AuthenticationProperties(),
  ): PasskeyRelyingParty? {
    val properties = TolgeeProperties(frontEndUrl = frontEndUrl, authentication = authentication)
    return PasskeyRelyingPartyProvider(FrontendUrlProvider(properties), properties).find()
  }
}
