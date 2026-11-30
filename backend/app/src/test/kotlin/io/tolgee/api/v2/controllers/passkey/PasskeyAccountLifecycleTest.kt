package io.tolgee.api.v2.controllers.passkey

import io.tolgee.api.isMfaEnabled
import io.tolgee.dtos.request.auth.AuthProviderChangeData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.ThirdPartyAuthType
import io.tolgee.repository.UserAccountRepository
import io.tolgee.repository.passkey.WebauthnChallengeRepository
import io.tolgee.service.security.AuthProviderChangeService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class PasskeyAccountLifecycleTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var authProviderChangeService: AuthProviderChangeService

  @Autowired
  private lateinit var userAccountRepository: UserAccountRepository

  @Autowired
  private lateinit var challengeRepository: WebauthnChallengeRepository

  @Test
  fun `switching to SSO deletes passkeys and turns MFA off`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    registrationOptions()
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
      it.hasPasskeys.assert.isFalse()
      it.webauthnUserHandle.assert.isNull()
      it.isMfaEnabled.assert.isFalse()
      it.mfaRecoveryCodes.assert.isEmpty()
    }
  }

  @Test
  fun `deleting own account removes passkeys`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    registrationOptions()

    performAuthDelete("/v2/user").andIsOk

    assertPasskeysRemovedFromDeletedUser()
  }

  @Test
  fun `deleting users by username removes passkeys`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    registrationOptions()

    userAccountService.deleteByUserNames(listOf(user.username))

    assertPasskeysRemovedFromDeletedUser()
  }

  @Test
  fun `organization member listing reports MFA for a passkey-only user`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val organizationId = testData.userAccountBuilder.defaultOrganizationBuilder.self.id

    performAuthGet("/v2/organizations/$organizationId/users").andIsOk.andAssertThatJson {
      node("_embedded.usersInOrganization[0].username").isEqualTo(user.username)
      node("_embedded.usersInOrganization[0].mfaEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `project member listing reports MFA for a passkey-only user`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())

    performAuthGet("/v2/projects/${testData.project.id}/users").andIsOk.andAssertThatJson {
      node("_embedded.users[0].username").isEqualTo(user.username)
      node("_embedded.users[0].mfaEnabled").isEqualTo(true)
    }
  }

  private fun assertPasskeysRemovedFromDeletedUser() {
    passkeyCount(user).assert.isEqualTo(0)
    challengeCount(user).assert.isEqualTo(0)
    userAccountRepository.findById(user.id).get().let {
      it.deletedAt.assert.isNotNull
      it.hasPasskeys.assert.isFalse()
      it.webauthnUserHandle.assert.isNull()
    }
  }

  private fun challengeCount(user: UserAccount) = challengeRepository.findAll().count { it.userAccount.id == user.id }
}
