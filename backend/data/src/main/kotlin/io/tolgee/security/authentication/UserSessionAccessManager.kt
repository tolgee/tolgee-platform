package io.tolgee.security.authentication

import io.tolgee.component.CurrentDateProvider
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.constants.Message
import io.tolgee.exceptions.AuthExpiredException
import io.tolgee.service.security.UserSessionService
import io.tolgee.util.Logging
import org.springframework.context.annotation.Lazy
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component

/**
 * Decides whether the session behind a token is still allowed to authenticate. Sits on every
 * authenticated request, so it answers from memory and only reads the database when it has nothing
 * cached for the device.
 */
@Component
class UserSessionAccessManager(
  private val jdbcTemplate: JdbcTemplate,
  @Lazy
  private val userSessionService: UserSessionService,
  private val userSessionHotCache: UserSessionHotCache,
  private val currentDateProvider: CurrentDateProvider,
  private val tolgeeProperties: TolgeeProperties,
) : Logging {
  private val authenticationProperties get() = tolgeeProperties.authentication

  /**
   * @return Whether the session currently allows a super token.
   */
  fun checkSessionAndTrackUsage(
    deviceId: String,
    userAccountId: Long,
    actingUserAccountId: Long?,
  ): Boolean {
    val entry = userSessionHotCache.get(deviceId, ::readSession) ?: throw expired()
    val now = currentDateProvider.date.time
    if (entry.revoked) throw expired()
    if (entry.expiresAt <= now) throw expired()
    if (entry.userAccountId != userAccountId) throw expired()
    if (entry.actingUserAccountId != actingUserAccountId) throw expired()
    trackUsage(deviceId, entry)
    return (entry.superExpiresAt ?: 0) > now
  }

  private fun expired() = AuthExpiredException(Message.EXPIRED_JWT_TOKEN)

  // JDBC, not JPA: a JPA query would flush the caller's half-built entities mid-request
  private fun readSession(deviceId: String): UserSessionHotCache.Entry? =
    jdbcTemplate
      .query(
        "select user_account_id, acting_user_account_id, revoked_at, expires_at, super_expires_at, " +
          "last_used_at, created_at from user_session where device_id = ?",
        { rs, _ ->
          UserSessionHotCache.Entry(
            userAccountId = rs.getLong("user_account_id"),
            actingUserAccountId = rs.getObject("acting_user_account_id") as Long?,
            revoked = rs.getTimestamp("revoked_at") != null,
            expiresAt = rs.getTimestamp("expires_at").time,
            superExpiresAt = rs.getTimestamp("super_expires_at")?.time,
            // a never-used session is as recent as its creation, so the first write waits an interval
            lastUsedWrittenAt = (rs.getTimestamp("last_used_at") ?: rs.getTimestamp("created_at")).time,
          )
        },
        deviceId,
      ).firstOrNull()

  /**
   * The stamp is moved before the write is dispatched, so a burst of concurrent requests produces
   * one write rather than one per request.
   */
  private fun trackUsage(
    deviceId: String,
    entry: UserSessionHotCache.Entry,
  ) {
    val now = currentDateProvider.date
    val interval = authenticationProperties.sessionAudit.sessionLastUsedUpdateIntervalMs
    if (now.time - entry.lastUsedWrittenAt <= interval) {
      return
    }

    entry.lastUsedWrittenAt = now.time
    userSessionService.updateLastUsedAsync(deviceId, now)
  }
}
