package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.data.client.Origin
import io.tolgee.api.isMfaEnabled
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.dtos.security.passkey.PasskeyAssertionCredentialDto
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsConflict
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.UserAccount
import io.tolgee.model.notifications.NotificationType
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
    performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andAssertThatJson {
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
  fun `registration options do not need a super token`() {
    useNonSuperToken()
    performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk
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
      it.hasPasskeys.assert.isTrue()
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
    }

    register(PasskeyTestAuthenticator())
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
  }

  @Test
  fun `adding and removing a passkey keeps TOTP, recovery codes and sessions of a TOTP user`() {
    loginAs(testData.totpUser)
    val codes = listOf("aaaa-bbbb-cccc-dddd")
    executeInNewTransaction {
      userAccountService.setMfaRecoveryCodes(userAccountService.get(testData.totpUser.id), codes)
    }
    val oldToken = tokenIssuedEarlier(testData.totpUser.id)

    val passkeyId = register(PasskeyTestAuthenticator())["id"].asLong()
    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk

    persistedUser(testData.totpUser.id).let {
      it.totpKey.assert.isEqualTo(PasskeysTestData.TOTP_KEY)
      it.mfaRecoveryCodes.assert.isEqualTo(codes)
      it.hasPasskeys.assert.isFalse()
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("mfaEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `register needs a super token and the same body can be retried after step-up`() {
    useNonSuperToken()
    val body = registrationBody(PasskeyTestAuthenticator())

    performAuthPost("/v2/user/passkeys", body)
      .andIsForbidden
      .andHasErrorMessage(Message.EXPIRED_SUPER_JWT_TOKEN)
    passkeyCount(user).assert.isEqualTo(0)

    refreshJwtToken()
    performAuthPost("/v2/user/passkeys", body).andIsOk
    passkeyCount(user).assert.isEqualTo(1)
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
    performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andAssertThatJson {
      node("options.excludeCredentials").isArray.hasSize(1)
      node("options.excludeCredentials[0].type").isEqualTo("public-key")
      node("options.excludeCredentials[0].transports").isArray.containsExactly("internal", "hybrid")
    }
  }

  @Test
  fun `lists, renames and deletes passkeys without revoking sessions`() {
    val firstId = register(PasskeyTestAuthenticator(), name = "First")["id"].asLong()
    register(PasskeyTestAuthenticator())

    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys").isArray.hasSize(2)
      node("_embedded.passkeys[0].name").isEqualTo("First")
      node("_embedded.passkeys[0].createdAt").isNotNull
      node("_embedded.passkeys[0].lastUsedAt").isNull()
      node("_embedded.passkeys[0]").isObject.doesNotContainKey("credentialId")
      node("_embedded.passkeys[1].name").isEqualTo("Passkey 2")
    }

    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to "  Renamed  ")).andIsOk.andAssertThatJson {
      node("name").isEqualTo("Renamed")
    }
    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to " ")).andIsBadRequest
    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to "a".repeat(101))).andIsBadRequest

    val oldToken = tokenIssuedEarlier()
    performAuthDelete("/v2/user/passkeys/$firstId")
      .andIsOk.andGetContentAsString.assert
      .isEmpty()
    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys").isArray.hasSize(1)
      node("_embedded.passkeys[0].name").isEqualTo("Passkey 2")
    }
    persistedUser().hasPasskeys.assert.isTrue()

    val lastId = passkeyRepository.findAllByUserAccountId(user.id).single().id
    performAuthDelete("/v2/user/passkeys/$lastId").andIsOk
    persistedUser().let {
      it.hasPasskeys.assert.isFalse()
      it.mfaRecoveryCodes.assert.isEmpty()
    }
    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("hasPasskeys").isEqualTo(false)
    }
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
    executeInNewTransaction {
      userAccountService.get(user.id).let {
        it.accountType = UserAccount.AccountType.MANAGED
        userAccountService.save(it)
      }
    }
    performAuthPost("/v2/user/passkeys/registration-options", null)
      .andIsBadRequest
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
  }

  @Test
  fun `passkeys are disabled without a usable front end url`() {
    val original = tolgeeProperties.frontEndUrl
    listOf(null, "http://dummy-url.com", "https://192.168.1.10").forEach { frontEndUrl ->
      tolgeeProperties.frontEndUrl = frontEndUrl
      try {
        performAuthPost("/v2/user/passkeys/registration-options", null)
          .andIsConflict
          .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
        performPost("/api/public/passkey/authentication-options", null)
          .andIsConflict
          .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
        performGet("/api/public/configuration").andIsOk.andAssertThatJson {
          node("passkeysEnabled").isEqualTo(false)
        }
      } finally {
        tolgeeProperties.frontEndUrl = original
      }
    }
    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("passkeysEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `step-up assertion is rejected when passkeys become unavailable`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = assertion(authenticator)
    val original = tolgeeProperties.frontEndUrl
    tolgeeProperties.frontEndUrl = null
    try {
      performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion))
        .andIsUnauthorized
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    } finally {
      tolgeeProperties.frontEndUrl = original
    }
  }

  @Test
  fun `step-up options require user verification and list own passkeys`() {
    register(PasskeyTestAuthenticator())
    performAuthPost("/v2/user/passkeys/authentication-options", null).andIsOk.andAssertThatJson {
      node("options.rpId").isEqualTo("dummy-url.com")
      node("options.userVerification").isEqualTo("required")
      node("options.allowCredentials").isArray.hasSize(1)
    }
  }

  @Test
  fun `step-up options fail without passkeys`() {
    performAuthPost("/v2/user/passkeys/authentication-options", null)
      .andIsBadRequest
      .andHasErrorMessage(Message.NO_PASSKEYS_REGISTERED)
  }

  @Test
  fun `user without TOTP generates super token with passkey`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    useNonSuperToken()

    val assertion = assertion(authenticator)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion)).andIsOk.andAssertThatJson {
      node("accessToken").isString.satisfies({ token ->
        jwtService.validateToken(token).assert.matches({ it.isSuperToken }, "super token")
      })
    }
    passkeyRepository.findAllByUserAccountId(user.id).single().let {
      it.lastUsedAt.assert.isNotNull
      it.signCount.assert.isGreaterThan(0)
    }

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `user without TOTP still generates super token with password`() {
    register(PasskeyTestAuthenticator())
    useNonSuperToken()
    performAuthPost("/v2/user/generate-super-token", mapOf("password" to PASSWORD)).andIsOk
  }

  @Test
  fun `TOTP user generates super token with passkey or TOTP code`() {
    loginAs(testData.totpUser)
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    useNonSuperToken()

    performAuthPost("/v2/user/generate-super-token", mapOf("password" to PASSWORD))
      .andIsUnauthorized
      .andHasErrorMessage(Message.MFA_ENABLED)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator))).andIsOk
    performAuthPost(
      "/v2/user/generate-super-token",
      mapOf("otp" to mfaService.generateStringCode(PasskeysTestData.TOTP_KEY)),
    ).andIsOk
  }

  @Test
  fun `step-up with passkey of another user fails`() {
    val othersAuthenticator = PasskeyTestAuthenticator()
    register(othersAuthenticator)
    val othersAssertionCredential = assertion(othersAuthenticator)["credential"]

    loginAs(testData.otherUser)
    register(PasskeyTestAuthenticator())
    val ownChallengeId = authenticationOptions()["challengeId"].asString()

    performAuthPost(
      "/v2/user/generate-super-token",
      mapOf("passkey" to mapOf("challengeId" to ownChallengeId, "credential" to othersAssertionCredential)),
    ).andIsUnauthorized.andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up with a sign-in challenge fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to loginAssertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `step-up assertion from another origin fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    authenticator.clientPlatform.origin = Origin("https://evil.example.com")

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion without user verification fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val options = authenticationOptions()
    val assertion = assertionFor(authenticator, options, withoutUserVerification(options["options"].toString()))
    PasskeyTestAuthenticator.isUserVerifiedAssertion(assertion["credential"]).assert.isFalse()

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion with regressed sign counter fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator))).andIsOk
    authenticator.authenticator.isCountUpEnabled = false

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion with user handle of someone else fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val tampered = assertion(authenticator).withResponseField("userHandle", randomBase64Url())

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion with credential id that is not base64url fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = assertion(authenticator)
    val tampered = assertion + ("credential" to (assertion["credential"] as Map<*, *>) + ("id" to "not base64url!"))

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion without credential is rejected by request validation`() {
    register(PasskeyTestAuthenticator())
    val challengeId = authenticationOptions()["challengeId"].asString()

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to mapOf("challengeId" to challengeId)))
      .andIsBadRequest
  }

  @Test
  fun `assertion without credential or response fails in the service`() {
    register(PasskeyTestAuthenticator())
    val withoutCredential = PasskeyAssertionDto(challengeId = authenticationOptions()["challengeId"].asString())
    val withoutResponse =
      PasskeyAssertionDto(
        challengeId = authenticationOptions()["challengeId"].asString(),
        credential = PasskeyAssertionCredentialDto(id = randomBase64Url()),
      )

    listOf(withoutCredential, withoutResponse).forEach { assertion ->
      assertThrows<AuthenticationException> { passkeyService.verifyAssertion(persistedUser(), assertion) }
        .assert
        .matches({ it.tolgeeMessage == Message.INVALID_PASSKEY }, "INVALID_PASSKEY")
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
