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

  fun checkSessionAndTrackUsage(
    deviceId: String,
    userAccountId: Long,
    actingUserAccountId: Long?,
  ) {
    val entry = userSessionHotCache.get(deviceId) ?: loadEntry(deviceId) ?: throw expired()
    if (entry.revoked) throw expired()
    if (entry.userAccountId != userAccountId) throw expired()
    if (entry.actingUserAccountId != actingUserAccountId) throw expired()
    trackUsage(deviceId, entry)
  }

  private fun loadEntry(deviceId: String): UserSessionHotCache.Entry? {
    val session = readSession(deviceId) ?: return null
    val entry =
      UserSessionHotCache.Entry(
        userAccountId = session.userAccountId,
        actingUserAccountId = session.actingUserAccountId,
        revoked = session.revoked,
        // a session that was never used yet is as recent as its creation, so the first write can
        // wait for the interval instead of landing on every fresh login
        lastUsedWrittenAt = session.lastUsedAt ?: session.createdAt,
      )
    userSessionHotCache.put(deviceId, entry)
    return entry
  }

  private fun expired() = AuthExpiredException(Message.EXPIRED_JWT_TOKEN)

  /**
   * Deliberately not a JPA query. This runs on the authentication filter, inside whatever
   * transaction the request has already opened, and Hibernate flushes a persistence context before
   * querying it - flushing a caller's half-built entities on the way past changed the outcome of an
   * unrelated import request. Reading through JDBC keeps the caller's context untouched, and avoids
   * hydrating an entity on a hot path for four columns.
   */
  private fun readSession(deviceId: String): SessionRow? =
    jdbcTemplate
      .query(
        "select user_account_id, acting_user_account_id, revoked_at, last_used_at, created_at from user_session " +
          "where device_id = ?",
        { rs, _ ->
          SessionRow(
            userAccountId = rs.getLong("user_account_id"),
            actingUserAccountId = rs.getObject("acting_user_account_id") as Long?,
            revoked = rs.getTimestamp("revoked_at") != null,
            lastUsedAt = rs.getTimestamp("last_used_at")?.time,
            createdAt = rs.getTimestamp("created_at")?.time ?: 0,
          )
        },
        deviceId,
      ).firstOrNull()

  private data class SessionRow(
    val userAccountId: Long,
    val actingUserAccountId: Long?,
    val revoked: Boolean,
    val lastUsedAt: Long?,
    val createdAt: Long,
  )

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
