package io.tolgee.api.v2.controllers.passkey

import io.tolgee.dtos.request.auth.AuthProviderChangeData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.AllTokensInvalidatedTrigger
import io.tolgee.model.enums.ThirdPartyAuthType
import io.tolgee.repository.UserAccountRepository
import io.tolgee.service.security.AuthProviderChangeService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class PasskeyAccountLifecycleTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var authProviderChangeService: AuthProviderChangeService

  @Autowired
  private lateinit var userAccountRepository: UserAccountRepository

  @Test
  fun `switching to SSO deletes passkeys and the required review`() {
    register(PasskeyTestAuthenticator())
    registrationOptions()
    changePassword()
    persistedUser().passkeysReviewRequired.assert.isTrue()
    val ssoGlobalEnabled = tolgeeProperties.authentication.ssoGlobal.enabled
    tolgeeProperties.authentication.ssoGlobal.enabled = true
    try {
      executeInNewTransaction {
        authProviderChangeService.apply(
          userAccountService.get(user.id),
          AuthProviderChangeData(ThirdPartyAuthType.SSO_GLOBAL, authId = "passkeys-sso-id"),
        )
      }
    } finally {
      tolgeeProperties.authentication.ssoGlobal.enabled = ssoGlobalEnabled
    }

    passkeyCount(user).assert.isEqualTo(0)
    challengeCount(user).assert.isEqualTo(0)
    persistedUser().let {
      it.accountType.assert.isEqualTo(UserAccount.AccountType.MANAGED)
      it.webauthnUserHandle.assert.isNull()
      it.passkeysReviewRequired.assert.isFalse()
    }
  }

  @Test
  fun `deleting own account removes passkeys`() {
    register(PasskeyTestAuthenticator())
    registrationOptions()

    performAuthDelete("/v2/user").andIsOk

    assertPasskeysRemovedFromDeletedUser()
  }

  @Test
  fun `deleting a member together with the owner of their organization succeeds`() {
    val member = testData.memberUser
    loginAs(member)
    register(PasskeyTestAuthenticator())

    userAccountService.deleteByUserNames(listOf(testData.otherUser.username, member.username))

    passkeyCount(member).assert.isEqualTo(0)
    userAccountRepository.findById(member.id).get().let {
      it.deletedAt.assert.isNotNull
      it.webauthnUserHandle.assert.isNull()
    }
  }

  @Test
  fun `deleting users by username removes passkeys`() {
    register(PasskeyTestAuthenticator())
    registrationOptions()

    userAccountService.deleteByUserNames(listOf(user.username))

    assertPasskeysRemovedFromDeletedUser()
  }

  @Test
  fun `organization member listing does not report MFA for a passkey-only user`() {
    register(PasskeyTestAuthenticator())
    val organizationId = testData.userAccountBuilder.defaultOrganizationBuilder.self.id

    performAuthGet("/v2/organizations/$organizationId/users").andIsOk.andAssertThatJson {
      node("_embedded.usersInOrganization[0].username").isEqualTo(user.username)
      node("_embedded.usersInOrganization[0].mfaEnabled").isEqualTo(false)
    }
  }

  @Test
  fun `project member listing does not report MFA for a passkey-only user`() {
    register(PasskeyTestAuthenticator())

    performAuthGet("/v2/projects/${testData.project.id}/users").andIsOk.andAssertThatJson {
      node("_embedded.users[0].username").isEqualTo(user.username)
      node("_embedded.users[0].mfaEnabled").isEqualTo(false)
    }
  }

  @Test
  fun `password change email does not mention passkeys for a user without them`() {
    changePassword()

    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil
        .newestEmailNotification()
        .assert
        .contains("Password has been changed for your account.")
        .contains("Check your security settings <a href=\"https://dummy-url.com/account/security\">here</a>.")
        .doesNotContain("passkeys")
    }
  }

  @Test
  fun `password change keeps passkeys and its email asks to review them`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    changePassword()

    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil
        .newestEmailNotification()
        .assert
        .contains("Password has been changed for your account.")
        .contains(
          "Your account has passkeys that can still be used to sign in. Please review them in " +
            "<a href=\"https://dummy-url.com/account/security\">Account security</a> " +
            "and remove any you do not recognize.",
        ).doesNotContain("Check your security settings")
    }
    passkeyCount(user).assert.isEqualTo(1)
    performPost("/api/public/passkey/login", loginAssertion(authenticator)).andIsOk
  }

  @Test
  fun `password reset keeps passkeys and sends no email`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil.newestEmailNotification().assert.contains("A new passkey has been added")
    }
    notificationUtil.init()

    executeInNewTransaction {
      userAccountService.setUserPassword(
        userAccountService.get(user.id),
        "another new password",
        AllTokensInvalidatedTrigger.PASSWORD_CHANGE,
      )
    }

    passkeyCount(user).assert.isEqualTo(1)
    performPost("/api/public/passkey/login", loginAssertion(authenticator)).andIsOk
    notificationUtil.assertNoEmailNotifications()
  }

  private fun changePassword() {
    performAuthPut(
      "/v2/user/password",
      mapOf("currentPassword" to PASSWORD, "password" to "a brand new password"),
    ).andIsOk
  }

  private fun assertPasskeysRemovedFromDeletedUser() {
    passkeyCount(user).assert.isEqualTo(0)
    challengeCount(user).assert.isEqualTo(0)
    userAccountRepository.findById(user.id).get().let {
      it.deletedAt.assert.isNotNull
      it.webauthnUserHandle.assert.isNull()
    }
  }
}
