package io.tolgee.ee.component.gitIntegration

import io.jsonwebtoken.Jwts
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import org.springframework.http.HttpMethod
import org.springframework.stereotype.Component
import java.net.URI
import java.security.PrivateKey
import java.time.Instant
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

@Component
class GitHubAppAuth(
  private val http: GitHubHttp,
  private val tolgeeProperties: TolgeeProperties,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val privateKey: PrivateKey by lazy {
    RsaPrivateKeyReader.read(checkNotNull(tolgeeProperties.git.github.privateKey))
  }

  // ponytail: tokens are kept per node, so every node asks GitHub for its own. Move them to the
  // shared cache if the number of token requests ever matters.
  private val installationTokens = ConcurrentHashMap<Long, InstallationToken>()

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

  /** Throws [GitHubHttpException] when GitHub refuses, for example because the app was removed. */
  fun installationToken(installationId: Long): String {
    val cached = installationTokens[installationId]
    if (cached != null && cached.usableUntil > currentDateProvider.date.time) return cached.token
    val response =
      http.json(HttpMethod.POST, URI("$API/app/installations/$installationId/access_tokens"), appJwt())
    val expiresAt = Instant.parse(response.get("expires_at").asString()).toEpochMilli()
    val token = InstallationToken(response.get("token").asString(), expiresAt - EXPIRY_MARGIN_MS)
    installationTokens[installationId] = token
    return token.token
  }

  private class InstallationToken(
    val token: String,
    val usableUntil: Long,
  )

  companion object {
    const val API = "https://api.github.com"
    private const val CLOCK_DRIFT_ALLOWANCE_MS = 30_000L
    private const val VALIDITY_MS = 9 * 60_000L
    private const val EXPIRY_MARGIN_MS = 60_000L
  }
}
