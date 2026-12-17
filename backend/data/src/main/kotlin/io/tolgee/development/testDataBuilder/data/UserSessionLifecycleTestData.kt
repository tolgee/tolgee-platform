package io.tolgee.development.testDataBuilder.data

import io.tolgee.development.testDataBuilder.builders.UserAccountBuilder
import io.tolgee.model.UserAccount
import io.tolgee.model.UserSession
import io.tolgee.model.enums.UserSessionType
import java.util.Date

class UserSessionLifecycleTestData : BaseTestData() {
  val otherUserAccountBuilder: UserAccountBuilder = root.addUserAccount { username = "session-lifecycle-other" }
  val otherUser: UserAccount get() = otherUserAccountBuilder.self

  private val now = Date()

  val revokedSession: UserSession =
    otherUserAccountBuilder
      .addSession {
        type = UserSessionType.LOGIN_GITHUB
        ip = "1.1.1.1"
        userAgent = "old-agent"
        expiresAt = Date(now.time + 60_000)
        lastUsedAt = Date(now.time - 100_000)
        revokedAt = Date(now.time - 100_000)
      }.self

  init {
    root.rawUpdateAfterSave(
      "update user_session set revoked_by_id = :userId, acting_user_account_id = :userId where id = :id",
    ) { mapOf("userId" to otherUser.id, "id" to revokedSession.id) }
  }
}
