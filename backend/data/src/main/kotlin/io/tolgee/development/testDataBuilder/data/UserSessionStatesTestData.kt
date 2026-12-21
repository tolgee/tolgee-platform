package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.UserAccount
import io.tolgee.model.UserSession
import io.tolgee.model.enums.UserSessionType
import java.util.Date

class UserSessionStatesTestData : ConnectedAppsTestData() {
  private val now = Date()
  val supporter: UserAccount =
    root
      .addUserAccount {
        username = "session-states-supporter"
        role = UserAccount.Role.SUPPORTER
      }.self

  val liveSession = addSession(userAccountBuilder) {}
  val staleSession = addSession(userAccountBuilder) { lastRefreshedAt = Date(now.time - 3_600_000) }
  val revokedSession = addSession(userAccountBuilder) { revokedAt = Date(now.time - 60_000) }
  val expiredSession = addSession(userAccountBuilder) { expiresAt = Date(now.time - 60_000) }
  val impersonationSession = addSession(userAccountBuilder) { type = UserSessionType.IMPERSONATION }
  val otherUserSession = addSession(otherUserAccountBuilder) {}

  private fun addSession(
    accountBuilder: UserAccountBuilder,
    configure: UserSession.() -> Unit,
  ): UserSession =
    accountBuilder
      .addSession {
        type = UserSessionType.LOGIN_NATIVE
        expiresAt = Date(now.time + 3_600_000)
        // older than any session a test creates, so the calling token's session lists first
        lastUsedAt = Date(now.time - 60_000)
        configure()
      }.self
}
