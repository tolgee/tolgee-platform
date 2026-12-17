/**
 * Copyright (C) 2023 Tolgee s.r.o. and contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.tolgee.security.authentication

import io.jsonwebtoken.Claims
import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.Jws
import io.jsonwebtoken.JwtParser
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.MalformedJwtException
import io.jsonwebtoken.UnsupportedJwtException
import io.jsonwebtoken.security.SignatureException
import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.dtos.cacheable.UserAccountDto
import io.tolgee.dtos.cacheable.isAdmin
import io.tolgee.dtos.cacheable.isSupporterOrAdmin
import io.tolgee.dtos.cacheable.isTokenInvalidated
import io.tolgee.exceptions.AuthExpiredException
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.exceptions.PermissionException
import io.tolgee.model.enums.UserSessionType
import io.tolgee.service.security.UserAccountService
import io.tolgee.service.security.UserSessionService
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.context.annotation.Lazy
import org.springframework.stereotype.Service
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Service
class JwtService(
  @Qualifier("jwt_signing_key")
  private val signingKey: SecretKey,
  private val tolgeeProperties: TolgeeProperties,
  private val currentDateProvider: CurrentDateProvider,
  private val userAccountService: UserAccountService,
  private val authenticationFacade: AuthenticationFacade,
  @Lazy
  private val userSessionService: UserSessionService,
  private val userSessionAccessManager: UserSessionAccessManager,
) {
  private val authenticationProperties get() = tolgeeProperties.authentication
  private val jwtParser: JwtParser =
    Jwts
      .parser()
      .clock { currentDateProvider.date }
      .verifyWith(signingKey)
      .build()

  /**
   * Emits an authentication token for the given user, starting a new session.
   *
   * @param userAccountId The user account ID this token belongs to.
   * @param type How the session this token belongs to was started.
   * @param actingAsUserAccountId The user account ID of the actor who initiated impersonation.
   * @param isReadOnly Whether the token allows read-only access or full read-write access.
   * @param isSuper Whether to emit a super-powered token or not.
   * @return An authentication token.
   */
  fun emitToken(
    userAccountId: Long,
    type: UserSessionType,
    actingAsUserAccountId: Long? = null,
    isReadOnly: Boolean = false,
    isSuper: Boolean = false,
  ): String {
    val token = buildToken(userAccountId, UUID.randomUUID().toString(), actingAsUserAccountId, isReadOnly, isSuper)
    userSessionService.startSession(
      deviceId = token.deviceId,
      userAccountId = userAccountId,
      type = type,
      actingUserAccountId = actingAsUserAccountId,
      expiresAt = token.expiresAt,
      superExpiresAt = token.superExpiresAt,
    )
    return token.value
  }

  /**
   * Emits a new token for an existing session, keeping its device.
   */
  fun emitRefreshToken(
    userAccountId: Long,
    deviceId: String,
    actingAsUserAccountId: Long? = null,
    isReadOnly: Boolean = false,
    isSuper: Boolean = false,
  ): String {
    val token = buildToken(userAccountId, deviceId, actingAsUserAccountId, isReadOnly, isSuper)
    userSessionService.refreshSession(
      deviceId = deviceId,
      userAccountId = userAccountId,
      actingUserAccountId = actingAsUserAccountId,
      expiresAt = token.expiresAt,
      superExpiresAt = token.superExpiresAt,
    )
    return token.value
  }

  /**
   * Emits a refreshed authentication token for the currently authenticated user, propagating existing
   * authentication flags if applicable.
   *
   * @param isSuper Whether to emit a super-powered token. Pass `null` to inherit the current
   *                authentication's super-token state. Defaults to `false`.
   * @return A refreshed authentication token.
   */
  fun emitTokenRefreshForCurrentUser(isSuper: Boolean? = false): String {
    return emitRefreshToken(
      userAccountId = authenticationFacade.authenticatedUser.id,
      deviceId = authenticationFacade.deviceId ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN),
      actingAsUserAccountId = authenticationFacade.actingUser?.id,
      isReadOnly = authenticationFacade.isReadOnly,
      isSuper = isSuper ?: authenticationFacade.isUserSuperAuthenticated,
    )
  }

  private class BuiltToken(
    val value: String,
    val deviceId: String,
    val expiresAt: Date,
    val superExpiresAt: Date?,
  )

  private fun buildToken(
    userAccountId: Long,
    deviceId: String,
    actingAsUserAccountId: Long?,
    isReadOnly: Boolean,
    isSuper: Boolean,
  ): BuiltToken {
    val now = currentDateProvider.date
    val expiration = Date(now.time + authenticationProperties.jwtExpiration)

    val builder =
      Jwts
        .builder()
        .signWith(signingKey)
        .issuedAt(now)
        .audience()
        .add(JWT_TOKEN_AUDIENCE)
        .and()
        .subject(userAccountId.toString())
        .expiration(expiration)
        .claim(JWT_TOKEN_DEVICE_ID_CLAIM, deviceId)

    if (actingAsUserAccountId != null) {
      builder.claim(JWT_TOKEN_ACTING_USER_ID_CLAIM, actingAsUserAccountId.toString())
    }

    if (isReadOnly) {
      builder.claim(JWT_TOKEN_READ_ONLY_CLAIM, true)
    }

    val superExpiration = Date(now.time + authenticationProperties.jwtSuperExpiration).takeIf { isSuper }
    if (superExpiration != null) {
      builder.claim(SUPER_JWT_TOKEN_EXPIRATION_CLAIM, superExpiration)
    }

    return BuiltToken(builder.compact(), deviceId, expiration, superExpiration)
  }

  fun emitAdminImpersonationToken(userAccountId: Long): String {
    return emitToken(
      userAccountId = userAccountId,
      type = UserSessionType.IMPERSONATION,
      actingAsUserAccountId = authenticationFacade.authenticatedUser.id,
      isReadOnly = false,
      isSuper = true,
    )
  }

  fun emitSupporterImpersonationToken(userAccountId: Long): String {
    return emitToken(
      userAccountId = userAccountId,
      type = UserSessionType.IMPERSONATION,
      actingAsUserAccountId = authenticationFacade.authenticatedUser.id,
      isReadOnly = true,
      isSuper = false,
    )
  }

  fun emitImpersonationToken(userAccountId: Long): String {
    if (authenticationFacade.authenticatedUser.isAdmin()) {
      return emitAdminImpersonationToken(userAccountId)
    }

    if (authenticationFacade.authenticatedUser.isSupporterOrAdmin()) {
      return emitSupporterImpersonationToken(userAccountId)
    }

    throw PermissionException()
  }

  /**
   * Emits a ticket for a given user.
   *
   * @param userAccountId The user account ID this ticket belongs to.
   * @param ticketType The type of ticket.
   * @param expiresAfter Amount of milliseconds after which the ticket will be expired.
   * @param data Arbitrary data to attach with the ticket.
   * @return A ticket.
   */
  fun emitTicket(
    userAccountId: Long,
    ticketType: TicketType,
    expiresAfter: Long = DEFAULT_TICKET_EXPIRATION_TIME,
    data: Map<String, String?>? = null,
  ): String {
    val now = currentDateProvider.date

    val builder =
      Jwts
        .builder()
        .signWith(signingKey)
        .issuedAt(now)
        .audience()
        .add(JWT_TICKET_AUDIENCE)
        .and()
        .subject(userAccountId.toString())
        .expiration(Date(now.time + expiresAfter))
        .claim(JWT_TICKET_TYPE_CLAIM, ticketType.name)

    if (data != null) {
      builder.claim(JWT_TICKET_DATA_CLAIM, data)
    }

    return builder.compact()
  }

  /**
   * Validates a token for a given user.
   *
   * @param token The JWT token to validate.
   * @return The authentication information.
   * @throws AuthenticationException The token is invalid or expired.
   */
  fun validateToken(token: String): TolgeeAuthentication {
    val jws = parseJwt(token)
    if (JWT_TOKEN_AUDIENCE !in jws.payload.audience.orEmpty()) {
      // This is not a token - possibly a ticket or something else.
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }

    val account = validateJwt(jws.payload)

    if (account.isTokenInvalidated(jws.payload.issuedAt?.toInstant())) {
      throw AuthExpiredException(Message.EXPIRED_JWT_TOKEN)
    }

    val actor = validateActor(jws.payload)

    val deviceId =
      jws.payload[JWT_TOKEN_DEVICE_ID_CLAIM] as? String
        ?: throw AuthExpiredException(Message.EXPIRED_JWT_TOKEN)

    val steClaim = jws.payload[SUPER_JWT_TOKEN_EXPIRATION_CLAIM] as? Long

    val roClaim = jws.payload[JWT_TOKEN_READ_ONLY_CLAIM] as? Boolean ?: false

    if (roClaim && account.isAdmin()) {
      // we don't allow admin accounts to be impersonated in read-only mode to make our lives easier
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }

    if (actor != null) {
      val canImpersonate = actor.isAdmin() || (roClaim && actor.isSupporterOrAdmin())
      if (!canImpersonate) {
        // actor got demoted and is no longer admin/supporter; impersonation not allowed
        throw AuthenticationException(Message.INVALID_JWT_TOKEN)
      }
    }

    val session =
      userSessionAccessManager.requireLiveSessionAndTrackUsage(
        deviceId = deviceId,
        userAccountId = account.id,
        actingUserAccountId = actor?.id,
      )
    val now = currentDateProvider.date.time
    val hasSuperPowers = session.allowsSuperAt(now) && steClaim != null && steClaim > now

    return TolgeeAuthentication(
      credentials = jws,
      deviceId = deviceId,
      userAccount = account,
      actingAsUserAccount = actor,
      isReadOnly = roClaim,
      isSuperToken = hasSuperPowers,
    )
  }

  /**
   * Validates a ticket for a given user.
   *
   * @param token The JWT ticket to validate.
   * @param expectedType The expected ticket type for the operation.
   * @return The authenticated user account.
   * @throws AuthenticationException The ticket is invalid or expired.
   */
  fun validateTicket(
    token: String,
    expectedType: TicketType,
  ): TicketAuthentication {
    val jws = parseJwt(token)
    if (JWT_TICKET_AUDIENCE !in jws.payload.audience.orEmpty()) {
      // This is not a token - possibly a token or something else.
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }

    val rawJwsType =
      jws.payload[JWT_TICKET_TYPE_CLAIM] as? String
        ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN)

    val jwsType =
      try {
        TicketType.valueOf(rawJwsType)
      } catch (e: IllegalArgumentException) {
        throw AuthenticationException(Message.INVALID_JWT_TOKEN)
      }
    if (jwsType != expectedType) {
      throw AuthenticationException(Message.INVALID_JWT_TOKEN)
    }

    val userAccount = guestImageTicketPrincipal(jws.payload, jwsType) ?: validateJwt(jws.payload)

    @Suppress("UNCHECKED_CAST") // Type safety: safe to do as the JWT comes from a trusted source (ourselves).
    val data = jws.payload.get(JWT_TICKET_DATA_CLAIM, Map::class.java) as? Map<String, String?>

    return TicketAuthentication(userAccount, data)
  }

  private fun guestImageTicketPrincipal(
    claims: Claims,
    type: TicketType,
  ): UserAccountDto? {
    if (type != TicketType.IMG_ACCESS) return null
    if (claims.subject.toLong() != TolgeeAuthentication.GUEST_USER_ID) return null
    return TolgeeAuthentication.GUEST_PRINCIPAL
  }

  private fun validateJwt(claims: Claims): UserAccountDto {
    val account =
      userAccountService.findDto(claims.subject.toLong())
        ?: throw AuthenticationException(Message.INVALID_JWT_TOKEN)

    if (account.isTokenInvalidated(claims.issuedAt?.toInstant())) {
      throw AuthenticationException(Message.EXPIRED_JWT_TOKEN)
    }

    return account
  }

  private fun validateActor(claims: Claims): UserAccountDto? {
    val actorId = claims[JWT_TOKEN_ACTING_USER_ID_CLAIM] as? String ?: return null
    val account =
      userAccountService.findDto(actorId.toLong())
        ?: throw AuthenticationException(Message.USER_NOT_FOUND)
    return account
  }

  private fun parseJwt(token: String): Jws<Claims> {
    try {
      return jwtParser.parseSignedClaims(token)
    } catch (ex: Exception) {
      when (ex) {
        is SignatureException,
        is MalformedJwtException,
        is UnsupportedJwtException,
        is IllegalArgumentException,
        -> throw AuthenticationException(Message.INVALID_JWT_TOKEN)

        is ExpiredJwtException -> throw AuthenticationException(Message.EXPIRED_JWT_TOKEN)
        else -> throw ex
      }
    }
  }

  companion object {
    const val JWT_TOKEN_AUDIENCE = "tg.tok"
    const val JWT_TICKET_AUDIENCE = "tg.tic"
    const val JWT_TICKET_TYPE_CLAIM = "t.typ"
    const val JWT_TICKET_DATA_CLAIM = "t.dat"
    const val SUPER_JWT_TOKEN_EXPIRATION_CLAIM = "ste"
    const val JWT_TOKEN_ACTING_USER_ID_CLAIM = "act.sub"
    const val JWT_TOKEN_READ_ONLY_CLAIM = "ro"
    const val JWT_TOKEN_DEVICE_ID_CLAIM = "d.id"

    const val DEFAULT_TICKET_EXPIRATION_TIME = 5 * 60 * 1000L // 5 minutes
  }

  enum class TicketType {
    AUTH_MFA,
    IMG_ACCESS,
    IMG_UPLOAD,
  }
}
