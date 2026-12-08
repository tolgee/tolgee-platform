package io.tolgee.api.v2.controllers.passkey

import io.tolgee.constants.Message
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.service.security.passkey.PasskeyService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class PasskeyReviewTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var passkeyService: PasskeyService

  @Test
  fun `password change requires a review of passkeys`() {
    register(PasskeyTestAuthenticator())
    assertReviewRequired(false)

    changePassword()

    assertReviewRequired(true)
  }

  @Test
  fun `password change requires no review from a user without passkeys`() {
    changePassword()

    assertReviewRequired(false)
  }

  @Test
  fun `password reset by link requires a review of passkeys`() {
    register(PasskeyTestAuthenticator())

    resetPasswordByLink(user)

    assertReviewRequired(true)
  }

  @Test
  fun `password reset by link requires no review from a user without passkeys`() {
    resetPasswordByLink(user)

    assertReviewRequired(false)
  }

  @Test
  fun `required review is reported after signing in elsewhere`() {
    register(PasskeyTestAuthenticator())
    changePassword()

    AuthorizedRequestFactory.init(login(user.username, NEW_PASSWORD).token)

    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("passkeysReviewRequired").isEqualTo(true)
    }
  }

  @Test
  fun `confirming the review clears it, also with a non-super token`() {
    register(PasskeyTestAuthenticator())
    changePassword()
    useNonSuperToken()

    performAuthPut("/v2/user/passkeys/review-confirmed", null).andIsOk

    assertReviewRequired(false)
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `confirming the review does not confirm it for another user`() {
    register(PasskeyTestAuthenticator())
    changePassword()

    loginAs(testData.otherUser)
    performAuthPut("/v2/user/passkeys/review-confirmed", null).andIsOk

    persistedUser().passkeysReviewRequired.assert.isTrue()
  }

  @Test
  fun `admin impersonating a user cannot confirm the review`() {
    register(PasskeyTestAuthenticator())
    changePassword()
    impersonateUserAsAdmin()

    performAuthPut("/v2/user/passkeys/review-confirmed", null)
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)

    persistedUser().passkeysReviewRequired.assert.isTrue()
    loginAs(user)
    assertReviewRequired(true)
  }

  @Test
  fun `deleting the last passkey clears the review, deleting another one does not`() {
    val firstId = register(PasskeyTestAuthenticator())["id"].asLong()
    val secondId = register(PasskeyTestAuthenticator())["id"].asLong()
    changePassword()

    performAuthDelete("/v2/user/passkeys/$firstId").andIsOk
    assertReviewRequired(true)

    performAuthDelete("/v2/user/passkeys/$secondId").andIsOk
    assertReviewRequired(false)
  }

  @Test
  fun `saving an account loaded before the password change keeps the required review`() {
    register(PasskeyTestAuthenticator())
    val loadedBeforeTheChange = persistedUser()
    changePassword()

    executeInNewTransaction { userAccountService.save(loadedBeforeTheChange) }

    persistedUser().passkeysReviewRequired.assert.isTrue()
  }

  @Test
  fun `deleting the last two passkeys at once clears the review`() {
    val firstId = register(PasskeyTestAuthenticator())["id"].asLong()
    val secondId = register(PasskeyTestAuthenticator())["id"].asLong()
    changePassword()
    val account = persistedUser()

    val concurrentDelete =
      executeInNewTransaction {
        passkeyService.delete(account, firstId)
        CompletableFuture
          .runAsync { passkeyService.delete(account, secondId) }
          .also { runCatching { it.get(1, TimeUnit.SECONDS) } }
      }
    concurrentDelete.get(10, TimeUnit.SECONDS)

    passkeyCount(user).assert.isEqualTo(0)
    persistedUser().passkeysReviewRequired.assert.isFalse()
  }

  private fun changePassword() {
    performAuthPut(
      "/v2/user/password",
      mapOf("currentPassword" to PASSWORD, "password" to NEW_PASSWORD),
    ).andIsOk
    loginAs(user)
  }

  private fun resetPasswordByLink(account: UserAccount) {
    executeInNewTransaction {
      userAccountService.setResetPasswordCode(userAccountService.get(account.id), RESET_CODE)
    }
    performPost(
      "/api/public/reset_password_set",
      mapOf("email" to account.username, "code" to RESET_CODE, "password" to NEW_PASSWORD),
    ).andIsOk
    loginAs(account)
  }

  private fun assertReviewRequired(expected: Boolean) {
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("passkeysReviewRequired").isEqualTo(expected)
    }
    persistedUser().passkeysReviewRequired.assert.isEqualTo(expected)
  }

  companion object {
    private const val NEW_PASSWORD = "a brand new password"
    private const val RESET_CODE = "reset-code"
  }
}
