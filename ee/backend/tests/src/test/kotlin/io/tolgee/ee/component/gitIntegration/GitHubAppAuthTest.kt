package io.tolgee.ee.component.gitIntegration

import io.jsonwebtoken.Jwts
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.springframework.web.client.RestTemplate
import java.util.Date

class GitHubAppAuthTest {
  private val keyPair = RsaKeyTestUtil.generate()
  private val now = Date(1_800_000_000_000)

  @Test
  fun `signs an app token GitHub accepts`() {
    val properties = TolgeeProperties()
    properties.git.github.appId = "123456"
    properties.git.github.privateKey = RsaKeyTestUtil.pkcs1Pem(keyPair)
    val dateProvider = mock<CurrentDateProvider> { on { date } doReturn now }

    val token = GitHubAppAuth(GitHubHttp(RestTemplate()), properties, dateProvider).appJwt()

    val parsed =
      Jwts
        .parser()
        .verifyWith(keyPair.public)
        .clock { now }
        .build()
        .parseSignedClaims(token)
    assertThat(parsed.header.algorithm).isEqualTo("RS256")
    assertThat(parsed.payload.issuer).isEqualTo("123456")
    assertThat(parsed.payload.issuedAt).isEqualTo(Date(now.time - 30_000))
    assertThat(parsed.payload.expiration).isEqualTo(Date(now.time + 9 * 60_000))
  }
}
