package io.tolgee.development.testDataBuilder.data

import io.tolgee.model.UserSession
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.util.addDays
import java.util.Date

class AuthSessionPurgeTestData(
  now: Date,
  sessionRetentionDays: Int,
  auditEventRetentionDays: Int,
  oldAuditEventCount: Int,
) : BaseTestData() {
  val expiredPastRetentionSession = addSession(now.addDays(-sessionRetentionDays - 1))
  val recentlyExpiredSession = addSession(now.addDays(-1))
  val revokedUnexpiredSession = addSession(now.addDays(10)) { revokedAt = now }

  init {
    repeat(oldAuditEventCount) {
      root.addAuthAuditEvent {
        type = AuthAuditEventType.LOGIN
        attemptedUsername = OLD_AUDIT_EVENT_USERNAME
      }
    }
    root.rawUpdateAfterSave(
      "update auth_audit_event set created_at = :date where attempted_username = :username",
    ) { mapOf("date" to now.addDays(-auditEventRetentionDays - 1), "username" to OLD_AUDIT_EVENT_USERNAME) }
  }

  private fun addSession(
    expiresAt: Date,
    configure: UserSession.() -> Unit = {},
  ): UserSession =
    userAccountBuilder
      .addSession {
        type = UserSessionType.LOGIN_NATIVE
        this.expiresAt = expiresAt
        configure()
      }.self

  companion object {
    const val OLD_AUDIT_EVENT_USERNAME = "purge-me"
  }
}
