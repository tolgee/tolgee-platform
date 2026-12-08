package io.tolgee.api.v2.controllers.passkey

import io.tolgee.api.isMfaEnabled
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.dtos.security.passkey.PasskeyRegistrationRequestDto
import io.tolgee.exceptions.BadRequestException
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsConflict
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType
import io.tolgee.model.notifications.NotificationTypeGroup
import io.tolgee.service.security.passkey.PasskeyService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import java.time.Duration
import java.util.Base64

class UserPasskeyControllerTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var passkeyService: PasskeyService

  @Test
  fun `returns registration options for a discoverable passkey with user verification`() {
    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof()).andIsOk.andAssertThatJson {
      node("challengeId").isString.isNotEmpty
      node("options.challenge").isString.isNotEmpty
      node("options.rp.id").isEqualTo("dummy-url.com")
      node("options.rp.name").isEqualTo("Tolgee")
      node("options.user.name").isEqualTo(user.username)
      node("options.pubKeyCredParams[0].alg").isEqualTo(-7)
      node("options.pubKeyCredParams[1].alg").isEqualTo(-257)
      node("options.excludeCredentials").isArray.isEmpty()
      node("options.authenticatorSelection.residentKey").isEqualTo("required")
      node("options.authenticatorSelection.requireResidentKey").isEqualTo(true)
      node("options.authenticatorSelection.userVerification").isEqualTo("required")
      node("options.attestation").isEqualTo("none")
      node("options.timeout").isEqualTo(300000)
    }
  }

  @Test
  fun `registers a passkey without touching two-factor authentication`() {
    val oldToken = tokenIssuedEarlier()

    val result = register(PasskeyTestAuthenticator(), name = "My laptop")

    result["name"].asString().assert.isEqualTo("My laptop")
    result["backedUp"].assert.isNotNull
    result.has("accessToken").assert.isFalse()
    result.has("recoveryCodes").assert.isFalse()
    persistedUser().let {
      it.isMfaEnabled.assert.isFalse()
      it.mfaRecoveryCodes.assert.isEmpty()
    }
    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("mfaEnabled").isEqualTo(false)
      node("hasPasskeys").isEqualTo(true)
      node("totpEnabled").isAbsent()
    }
  }

  @Test
  fun `adding a passkey sends the passkey added notification`() {
    register(PasskeyTestAuthenticator())
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil
        .newestEmailNotification()
        .assert
        .contains("A new passkey has been added to your account. It can be used to sign in instead of your password.")
        .contains(
          "If this was not you, remove the passkey in " +
            "<a href=\"https://dummy-url.com/account/security\">Account security</a> and change your password.",
        )
    }

    val firstNotificationId = notificationUtil.newestInAppNotification().id
    notificationUtil.init()

    register(PasskeyTestAuthenticator())

    notificationUtil.newestInAppNotification().let {
      it.id.assert.isNotEqualTo(firstNotificationId)
      it.type.assert.isEqualTo(NotificationType.PASSKEY_ADDED)
    }
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil.newestEmailNotification().assert.contains("A new passkey has been added to your account.")
    }
  }

  @Test
  fun `the passkey added notification cannot be switched off`() {
    listOf("IN_APP", "EMAIL").forEach { channel ->
      performAuthPut(
        "/v2/notification-settings",
        mapOf("group" to "ACCOUNT_SECURITY", "channel" to channel, "enabled" to false),
      ).andIsBadRequest
    }
    NotificationType.PASSKEY_ADDED.group.assert
      .isEqualTo(NotificationTypeGroup.ACCOUNT_SECURITY)
    notificationUtil.init()

    register(PasskeyTestAuthenticator())

    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil.newestEmailNotification().assert.contains("A new passkey has been added to your account.")
    }
  }

  @Test
  fun `adding and removing a passkey keeps TOTP, recovery codes and sessions of a TOTP user`() {
    loginAs(testData.totpUser)
    val oldToken = tokenIssuedEarlier(testData.totpUser.id)

    val passkeyId = register(PasskeyTestAuthenticator())["id"].asLong()
    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk

    persistedUser(testData.totpUser.id).let {
      it.totpKey.assert.isEqualTo(PasskeysTestData.TOTP_KEY)
      it.mfaRecoveryCodes.assert.containsExactly(PasskeysTestData.RECOVERY_CODE)
    }
    passkeyCount(testData.totpUser).assert.isEqualTo(0)
    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("mfaEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `delete needs a super token`() {
    val passkeyId = register(PasskeyTestAuthenticator())["id"].asLong()
    useNonSuperToken()
    performAuthDelete("/v2/user/passkeys/$passkeyId")
      .andIsForbidden
      .andHasErrorMessage(Message.EXPIRED_SUPER_JWT_TOKEN)
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `excludes already registered credentials`() {
    register(PasskeyTestAuthenticator())
    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof()).andIsOk.andAssertThatJson {
      node("options.excludeCredentials").isArray.hasSize(1)
      node("options.excludeCredentials[0].type").isEqualTo("public-key")
      node("options.excludeCredentials[0].transports").isArray.containsExactly("internal", "hybrid")
    }
  }

  @Test
  fun `lists own passkeys without exposing credential ids`() {
    register(PasskeyTestAuthenticator(), name = "First")
    loginAs(testData.otherUser)
    register(PasskeyTestAuthenticator(), name = "Other's")
    loginAs(user)

    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys").isArray.hasSize(1)
      node("_embedded.passkeys[0].name").isEqualTo("First")
      node("_embedded.passkeys[0].createdAt").isNotNull
      node("_embedded.passkeys[0].lastUsedAt").isNull()
      node("_embedded.passkeys[0]").isObject.doesNotContainKey("credentialId")
    }
  }

  @Test
  fun `unnamed passkeys get a numbered default name`() {
    register(PasskeyTestAuthenticator())
    register(PasskeyTestAuthenticator(), name = "  ")
    register(PasskeyTestAuthenticator())

    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys[0].name").isEqualTo("Passkey")
      node("_embedded.passkeys[1].name").isEqualTo("Passkey 2")
      node("_embedded.passkeys[2].name").isEqualTo("Passkey 3")
    }
  }

  @Test
  fun `rename trims the name and rejects blank or too long names`() {
    val id = register(PasskeyTestAuthenticator(), name = "First")["id"].asLong()

    performAuthPut("/v2/user/passkeys/$id", mapOf("name" to "  Renamed  ")).andIsOk.andAssertThatJson {
      node("name").isEqualTo("Renamed")
    }
    performAuthPut("/v2/user/passkeys/$id", mapOf("name" to " ")).andIsBadRequest
    performAuthPut("/v2/user/passkeys/$id", mapOf("name" to "a".repeat(101))).andIsBadRequest
    passkeyRepository
      .findAllByUserAccountId(user.id)
      .single()
      .name.assert
      .isEqualTo("Renamed")
  }

  @Test
  fun `hasPasskeys stays true until the last passkey is deleted`() {
    val firstId = register(PasskeyTestAuthenticator())["id"].asLong()
    val lastId = register(PasskeyTestAuthenticator())["id"].asLong()

    performAuthDelete("/v2/user/passkeys/$firstId").andIsOk
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("hasPasskeys").isEqualTo(true)
    }

    performAuthDelete("/v2/user/passkeys/$lastId").andIsOk
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("hasPasskeys").isEqualTo(false)
    }
  }

  @Test
  fun `deleting a passkey keeps existing sessions`() {
    val id = register(PasskeyTestAuthenticator())["id"].asLong()
    val oldToken = tokenIssuedEarlier()

    performAuthDelete("/v2/user/passkeys/$id").andIsOk

    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsOk
  }

  @Test
  fun `cannot see or modify passkeys of another user`() {
    val passkeyId = register(PasskeyTestAuthenticator())["id"].asLong()

    loginAs(testData.otherUser)
    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
    performAuthPut("/v2/user/passkeys/$passkeyId", mapOf("name" to "Mine")).andIsNotFound
    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsNotFound
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `registration challenge cannot be reused`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    performAuthPost("/v2/user/passkeys", body).andIsOk

    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `registration challenge of another user is rejected`() {
    val body = registrationBody(PasskeyTestAuthenticator())

    loginAs(testData.otherUser)
    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `expired registration challenge is rejected`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    moveCurrentDate(Duration.ofMinutes(6))

    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
    passkeyCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `registration from a different origin is rejected`() {
    val options = registrationOptions()
    val credential = PasskeyTestAuthenticator(origin = "https://evil.example.com").create(options["options"].toString())

    performAuthPost(
      "/v2/user/passkeys",
      mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential),
    ).andIsBadRequest.andHasErrorMessage(Message.INVALID_PASSKEY)
    passkeyCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `registration for a different rp id is rejected`() {
    val options = registrationOptions()
    val tamperedOptions = options["options"].toString().replace("\"dummy-url.com\"", "\"evil.example.com\"")
    val credential = PasskeyTestAuthenticator().create(tamperedOptions)

    performAuthPost(
      "/v2/user/passkeys",
      mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential),
    ).andIsBadRequest.andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `registration with credential id not matching the attested one is rejected`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    val tamperedBody = body + ("credential" to (body["credential"] as Map<*, *>) + ("id" to randomBase64Url()))

    performAuthPost("/v2/user/passkeys", tamperedBody)
      .andIsBadRequest
      .andHasErrorMessage(Message.INVALID_PASSKEY)
    passkeyCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `registration of an already registered credential is rejected`() {
    register(PasskeyTestAuthenticator())
    val body = registrationBody(PasskeyTestAuthenticator())
    val newCredentialId = Base64.getUrlDecoder().decode((body["credential"] as Map<*, *>)["id"] as String)
    executeInNewTransaction {
      passkeyRepository.findAllByUserAccountId(user.id).single().let {
        it.credentialId = newCredentialId
        passkeyRepository.save(it)
      }
    }

    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_ALREADY_REGISTERED)
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `managed account cannot register passkeys`() {
    loginAs(testData.managedUser)
    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof())
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
  }

  @Test
  fun `account without password cannot register passkeys`() {
    loginAs(testData.thirdPartyUser)
    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof())
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
  }

  @Test
  fun `account that became managed after getting registration options cannot register`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    executeInNewTransaction {
      userAccountService.get(user.id).let {
        it.accountType = UserAccount.AccountType.MANAGED
        userAccountService.save(it)
      }
    }

    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
    passkeyCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `account that became managed while its registration was in flight cannot register`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    val loadedBeforeTheChange = persistedUser()
    executeInNewTransaction {
      userAccountService.get(user.id).let {
        it.accountType = UserAccount.AccountType.MANAGED
        userAccountService.save(it)
      }
    }

    assertThrows<BadRequestException> {
      passkeyService.register(
        loadedBeforeTheChange,
        mapper.convertValue(body, PasskeyRegistrationRequestDto::class.java),
      )
    }.assert.matches(
      { it.tolgeeMessage == Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE },
      "OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE",
    )
    passkeyCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `admin impersonating a user cannot rename a passkey`() {
    val id = register(PasskeyTestAuthenticator(), name = "First")["id"].asLong()
    impersonateUserAsAdmin()

    performAuthPut("/v2/user/passkeys/$id", mapOf("name" to "Renamed"))
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)

    passkeyRepository
      .findAllByUserAccountId(user.id)
      .single()
      .name.assert
      .isEqualTo("First")
  }

  @Test
  fun `passkeys are disabled without a usable front end url`() {
    listOf(null, "http://dummy-url.com", "https://192.168.1.10").forEach { frontEndUrl ->
      withFrontEndUrl(frontEndUrl) {
        performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof())
          .andIsConflict
          .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
        challengeCount(user).assert.isEqualTo(0)
        performPost("/api/public/passkey/authentication-options", null)
          .andIsConflict
          .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
        performGet("/api/public/configuration").andIsOk.andAssertThatJson {
          node("passkeysEnabled").isEqualTo(false)
        }
      }
    }
    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("passkeysEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `user handle is stable for a user and differs between users`() {
    val firstHandle = registrationOptions()["options"]["user"]["id"].asString()
    register(PasskeyTestAuthenticator())
    val secondHandle = registrationOptions()["options"]["user"]["id"].asString()

    loginAs(testData.otherUser)
    val otherUsersHandle = registrationOptions()["options"]["user"]["id"].asString()

    secondHandle.assert.isEqualTo(firstHandle)
    otherUsersHandle.assert.isNotEqualTo(firstHandle)
    Base64
      .getUrlDecoder()
      .decode(firstHandle)
      .assert
      .matches({ it.size == 64 }, "64 bytes")
    persistedUser().webauthnUserHandle.assert.isEqualTo(Base64.getUrlDecoder().decode(firstHandle))
  }

  @Test
  fun `saving an account loaded before its user handle was created keeps the handle`() {
    val loadedBeforeTheHandle = persistedUser()
    val handle = registrationOptions()["options"]["user"]["id"].asString()

    executeInNewTransaction { userAccountService.save(loadedBeforeTheHandle) }

    persistedUser().webauthnUserHandle.assert.isEqualTo(Base64.getUrlDecoder().decode(handle))
  }

  @Test
  fun `password login of a user with passkeys does not ask for a second factor`() {
    register(PasskeyTestAuthenticator())
    performPost("/api/public/generatetoken", mapOf("username" to user.username, "password" to PASSWORD)).andIsOk
  }

  @Test
  fun `passkeys do not enable TOTP endpoints`() {
    register(PasskeyTestAuthenticator())

    performAuthDelete("/v2/user/mfa/totp", mapOf("password" to PASSWORD))
      .andIsBadRequest
      .andHasErrorMessage(Message.MFA_NOT_ENABLED)
    performAuthPut("/v2/user/mfa/recovery", mapOf("password" to PASSWORD))
      .andIsBadRequest
      .andHasErrorMessage(Message.MFA_NOT_ENABLED)
  }
}
