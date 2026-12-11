package io.tolgee.security.authentication

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.JwtParser
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.security.SignatureException
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.AppsProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.AuthExpiredException
import io.tolgee.exceptions.AuthenticationException
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.stereotype.Service
import java.util.Date
import javax.crypto.SecretKey

@Service
class AppTokenService(
  @Qualifier("apps_jwt_signing_key")
  private val signingKey: SecretKey,
  private val appsProperties: AppsProperties,
  private val currentDateProvider: CurrentDateProvider,
) {
  private val jwtParser: JwtParser =
    Jwts
      .parser()
      .clock { currentDateProvider.date }
      .verifyWith(signingKey)
      .build()

  fun mintUserContextToken(
    installId: Long,
    userId: Long,
    isReadOnly: Boolean,
    actingAsUserAccountId: Long? = null,
  ): String {
    val builder =
      baseBuilder(installId)
        .subject(userId.toString())
        .claim(JWT_APP_TOKEN_CONTEXT_CLAIM, CONTEXT_USER)

    if (isReadOnly) {
      builder.claim(JWT_APP_TOKEN_READ_ONLY_CLAIM, true)
    }

    if (actingAsUserAccountId != null) {
      builder.claim(JWT_APP_TOKEN_ACTING_USER_ID_CLAIM, actingAsUserAccountId.toString())
    }

    return TOKEN_PREFIX + builder.compact()
  }

  fun mintInstallContextToken(installId: Long): String {
    return TOKEN_PREFIX +
      baseBuilder(installId)
        .claim(JWT_APP_TOKEN_CONTEXT_CLAIM, CONTEXT_INSTALL)
        .compact()
  }

  fun mintAppLevelToken(appId: Long): String {
    return TOKEN_PREFIX +
      Jwts
        .builder()
        .signWith(signingKey)
        .issuedAt(currentDateProvider.date)
        .audience()
        .add(JWT_APP_TOKEN_AUDIENCE)
        .and()
        .expiration(Date(currentDateProvider.date.time + appsProperties.tokenExpiration))
        .claim(JWT_APP_TOKEN_CONTEXT_CLAIM, CONTEXT_APP)
        .claim(JWT_APP_TOKEN_APP_ID_CLAIM, appId)
        .compact()
  }

  /** Whether the token is an app token at all — a [TOKEN_PREFIX]ed one, distinct from a user JWT. */
  fun isAppToken(token: String): Boolean = token.startsWith(TOKEN_PREFIX)

  private fun baseBuilder(installId: Long) =
    Jwts
      .builder()
      .signWith(signingKey)
      .issuedAt(currentDateProvider.date)
      .audience()
      .add(JWT_APP_TOKEN_AUDIENCE)
      .and()
      .expiration(Date(currentDateProvider.date.time + appsProperties.tokenExpiration))
      .claim(JWT_APP_TOKEN_INSTALL_ID_CLAIM, installId)

  fun validateToken(token: String): AppTokenClaims {
    if (!isAppToken(token)) {
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }
    val jws =
      try {
        jwtParser.parseSignedClaims(token.substring(TOKEN_PREFIX.length))
      } catch (ex: Exception) {
        when (ex) {
          is SignatureException,
          is MalformedJwtException,
          is UnsupportedJwtException,
          is IllegalArgumentException,
          -> throw AuthenticationException(Message.INVALID_JWT_TOKEN)
          is ExpiredJwtException -> throw AuthExpiredException(Message.EXPIRED_JWT_TOKEN)
          else -> throw ex
        }
      }

    if (JWT_APP_TOKEN_AUDIENCE !in jws.payload.audience.orEmpty()) {
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }

    if (jws.payload[JWT_APP_TOKEN_CONTEXT_CLAIM] == CONTEXT_APP) {
      val appId =
        (jws.payload[JWT_APP_TOKEN_APP_ID_CLAIM] as? Number)?.toLong()
          ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN)
      return AppTokenClaims(
        installId = null,
        appId = appId,
        isInstallContext = false,
        isAppContext = true,
        userId = null,
        issuedAt = jws.payload.issuedAt,
        isReadOnly = false,
      )
    }

    val installId =
      (jws.payload[JWT_APP_TOKEN_INSTALL_ID_CLAIM] as? Number)?.toLong()
        ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN)

    val isReadOnly = jws.payload[JWT_APP_TOKEN_READ_ONLY_CLAIM] as? Boolean ?: false

    if (jws.payload[JWT_APP_TOKEN_CONTEXT_CLAIM] == CONTEXT_INSTALL) {
      return AppTokenClaims(
        installId = installId,
        isInstallContext = true,
        userId = null,
        issuedAt = jws.payload.issuedAt,
        isReadOnly = isReadOnly,
      )
    }

    val userId =
      jws.payload.subject?.toLongOrNull()
        ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN)

    return AppTokenClaims(
      installId = installId,
      isInstallContext = false,
      userId = userId,
      issuedAt = jws.payload.issuedAt,
      isReadOnly = isReadOnly,
      actingAsUserId = (jws.payload[JWT_APP_TOKEN_ACTING_USER_ID_CLAIM] as? String)?.toLong(),
    )
  }

  companion object {
    const val TOKEN_PREFIX = "tgapp_"
    const val JWT_APP_TOKEN_AUDIENCE = "tg.app"
    const val JWT_APP_TOKEN_INSTALL_ID_CLAIM = "tg.app.inst"
    const val JWT_APP_TOKEN_APP_ID_CLAIM = "tg.app.app"
    const val JWT_APP_TOKEN_CONTEXT_CLAIM = "tg.app.ctx"
    const val JWT_APP_TOKEN_READ_ONLY_CLAIM = "tg.app.ro"
    const val JWT_APP_TOKEN_ACTING_USER_ID_CLAIM = "tg.app.act"
    const val CONTEXT_USER = "user"
    const val CONTEXT_INSTALL = "install"
    const val CONTEXT_APP = "app"
  }
}

data class AppTokenClaims(
  val installId: Long?,
  val isInstallContext: Boolean,
  val userId: Long?,
  val issuedAt: Date,
  val isReadOnly: Boolean,
  val appId: Long? = null,
  val isAppContext: Boolean = false,
  val actingAsUserId: Long? = null,
)
