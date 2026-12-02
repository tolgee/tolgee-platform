package io.tolgee.ee.component.gitIntegration

import io.jsonwebtoken.Jwts
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.stereotype.Component
import java.security.PrivateKey
import java.util.Date

@Component
class GitHubAppAuth(
  private val tolgeeProperties: TolgeeProperties,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val privateKey: PrivateKey by lazy {
    RsaPrivateKeyReader.read(checkNotNull(tolgeeProperties.git.github.privateKey))
  }

  fun appJwt(): String {
    val now = currentDateProvider.date.time
    return Jwts
      .builder()
      .issuer(tolgeeProperties.git.github.appId)
      // GitHub refuses a token issued "in the future" when its clock is behind ours.
      .issuedAt(Date(now - CLOCK_DRIFT_ALLOWANCE_MS))
      .expiration(Date(now + VALIDITY_MS))
      .signWith(privateKey, Jwts.SIG.RS256)
      .compact()
  }

  companion object {
    private const val CLOCK_DRIFT_ALLOWANCE_MS = 30_000L
    private const val VALIDITY_MS = 9 * 60_000L
  }
}
