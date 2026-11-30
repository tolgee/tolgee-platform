package io.tolgee.api.v2.controllers.passkey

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
import tools.jackson.databind.node.NullNode
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64

class UserPasskeyControllerTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var passkeyService: PasskeyService

  @Test
  fun `returns registration options in the WebAuthn JSON shape`() {
    performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andAssertThatJson {
      node("challengeId").isString.isNotEmpty
      node("options.challenge").isString.isNotEmpty
      node("options.rp.id").isEqualTo("dummy-url.com")
      node("options.rp.name").isEqualTo("Tolgee")
      node("options.user.name").isEqualTo(user.username)
      node("options.pubKeyCredParams[0].alg").isEqualTo(-7)
      node("options.pubKeyCredParams[1].alg").isEqualTo(-257)
      node("options.excludeCredentials").isArray.isEmpty()
      node("options.authenticatorSelection.residentKey").isEqualTo("preferred")
      node("options.authenticatorSelection.userVerification").isEqualTo("preferred")
      node("options.attestation").isEqualTo("none")
      node("options.timeout").isEqualTo(300000)
    }
  }

  @Test
  fun `first passkey enables MFA, returns recovery codes and revokes other sessions`() {
    val oldToken = tokenIssuedEarlier()
    val result = registerAndUseNewToken(PasskeyTestAuthenticator(), name = "My laptop")

    result["passkey"]["name"].asString().assert.isEqualTo("My laptop")
    result["recoveryCodes"].assert.hasSize(10)
    jwtService.validateToken(result["accessToken"].asString()).assert.matches({ it.isSuperToken }, "super token")

    persistedUser().let {
      it.hasPasskeys.assert.isTrue()
      it.isMfaEnabled.assert.isTrue()
      it.mfaRecoveryCodes.assert.hasSize(10)
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.MFA_ENABLED)

    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsUnauthorized
    AuthorizedRequestFactory.init(result["accessToken"].asString())
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("mfaEnabled").isEqualTo(true)
      node("totpEnabled").isEqualTo(false)
      node("hasPasskeys").isEqualTo(true)
    }
  }

  @Test
  fun `second passkey keeps sessions and sends passkey added notification`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val tokenAfterFirst = AuthorizedRequestFactory.token
    val codes = persistedUser().mfaRecoveryCodes

    val result = registerAndUseNewToken(PasskeyTestAuthenticator())
    result["recoveryCodes"].assert.isEqualTo(NullNode.instance)
    result["passkey"]["name"].asString().assert.isEqualTo("Passkey 2")
    persistedUser().mfaRecoveryCodes.assert.isEqualTo(codes)
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
    waitForNotThrowing(timeout = 2000, pollTime = 25) {
      notificationUtil.newestEmailNotification().assert.contains("A new passkey has been added to your account")
    }

    AuthorizedRequestFactory.init(tokenAfterFirst)
    performAuthGet("/v2/user").andIsOk
  }

  @Test
  fun `excludes already registered credentials`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andAssertThatJson {
      node("options.excludeCredentials").isArray.hasSize(1)
      node("options.excludeCredentials[0].type").isEqualTo("public-key")
      node("options.excludeCredentials[0].transports").isArray.containsExactly("internal", "hybrid")
    }
  }

  @Test
  fun `lists, renames and deletes passkeys`() {
    val first = registerAndUseNewToken(PasskeyTestAuthenticator(), name = "First")
    registerAndUseNewToken(PasskeyTestAuthenticator(), name = "Second")
    val firstId = first["passkey"]["id"].asLong()

    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys").isArray.hasSize(2)
      node("_embedded.passkeys[0].name").isEqualTo("First")
      node("_embedded.passkeys[0].createdAt").isNotNull
      node("_embedded.passkeys[0].lastUsedAt").isNull()
      node("_embedded.passkeys[0]").isObject.doesNotContainKey("credentialId")
    }

    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to "  Renamed  ")).andIsOk.andAssertThatJson {
      node("name").isEqualTo("Renamed")
    }
    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to " ")).andIsBadRequest
    performAuthPut("/v2/user/passkeys/$firstId", mapOf("name" to "a".repeat(101))).andIsBadRequest

    performAuthDelete("/v2/user/passkeys/$firstId").andIsOk
    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded.passkeys").isArray.hasSize(1)
      node("_embedded.passkeys[0].name").isEqualTo("Second")
    }
    persistedUser().let {
      it.hasPasskeys.assert.isTrue()
      it.mfaRecoveryCodes.assert.hasSize(10)
    }
  }

  @Test
  fun `deleting the last passkey disables MFA and clears recovery codes`() {
    val passkeyId = registerAndUseNewToken(PasskeyTestAuthenticator())["passkey"]["id"].asLong()
    val oldToken = tokenIssuedEarlier()

    val response = performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk.andGetContentAsString
    persistedUser().let {
      it.hasPasskeys.assert.isFalse()
      it.isMfaEnabled.assert.isFalse()
      it.mfaRecoveryCodes.assert.isEmpty()
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.MFA_DISABLED)

    AuthorizedRequestFactory.init(oldToken)
    performAuthGet("/v2/user").andIsUnauthorized
    AuthorizedRequestFactory.init(mapper.readTree(response)["accessToken"].asString())
    performAuthGet("/v2/user").andIsOk
  }

  @Test
  fun `cannot see or modify passkeys of another user`() {
    val passkeyId = registerAndUseNewToken(PasskeyTestAuthenticator())["passkey"]["id"].asLong()

    userAccount = testData.otherUser
    performAuthGet("/v2/user/passkeys").andIsOk.andAssertThatJson {
      node("_embedded").isAbsent()
    }
    performAuthPut("/v2/user/passkeys/$passkeyId", mapOf("name" to "Mine")).andIsNotFound
    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsNotFound
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `registration challenge cannot be reused`() {
    val authenticator = PasskeyTestAuthenticator()
    val options = registrationOptions()
    val credential = authenticator.create(options["options"].toString())
    val body = mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential)
    performAuthPost("/v2/user/passkeys", body).andIsOk
    refreshJwtToken()

    performAuthPost("/v2/user/passkeys", body)
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `expired registration challenge is rejected`() {
    val options = registrationOptions()
    val credential = PasskeyTestAuthenticator().create(options["options"].toString())
    moveCurrentDate(Duration.ofMinutes(6))

    performAuthPost(
      "/v2/user/passkeys",
      mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential),
    ).andIsBadRequest.andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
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
  fun `registration requires super token`() {
    AuthorizedRequestFactory.init(jwtService.emitToken(user.id, isSuper = false))
    performAuthPost("/v2/user/passkeys/registration-options", null)
      .andIsForbidden
      .andHasErrorMessage(Message.EXPIRED_SUPER_JWT_TOKEN)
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
  fun `passkeys are disabled without front end url`() {
    val original = tolgeeProperties.frontEndUrl
    tolgeeProperties.frontEndUrl = null
    try {
      performAuthPost("/v2/user/passkeys/registration-options", null)
        .andIsConflict
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
      performGet("/api/public/configuration").andIsOk.andAssertThatJson {
        node("passkeysEnabled").isEqualTo(false)
      }
    } finally {
      tolgeeProperties.frontEndUrl = original
    }
    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("passkeysEnabled").isEqualTo(true)
    }
  }

  @Test
  fun `generates super token with passkey`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    useNonSuperToken()

    val assertion = assertion(authenticator)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion)).andIsOk.andAssertThatJson {
      node("accessToken").isString.satisfies({ token ->
        jwtService.validateToken(token).assert.matches({
          it.isSuperToken
        }, "super token")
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
  fun `step-up with passkey of another user fails`() {
    val othersAuthenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(othersAuthenticator)
    val othersAssertionCredential = assertion(othersAuthenticator)["credential"]

    userAccount = testData.otherUser
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val ownChallengeId = authenticationOptions()["challengeId"].asString()

    performAuthPost(
      "/v2/user/generate-super-token",
      mapOf("passkey" to mapOf("challengeId" to ownChallengeId, "credential" to othersAssertionCredential)),
    ).andIsUnauthorized.andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `assertion from another origin fails`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    authenticator.clientPlatform.origin =
      com.webauthn4j.data.client
        .Origin("https://evil.example.com")

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `assertion with regressed sign counter fails`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator))).andIsOk
    authenticator.authenticator.isCountUpEnabled = false

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up without second factor tells which methods are available`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    performAuthPost("/v2/user/generate-super-token", mapOf("password" to PasskeysTestData.PASSWORD))
      .andIsUnauthorized
      .andAssertThatJson {
        node("code").isEqualTo("mfa_enabled")
        node("params").isArray.containsExactly("passkey")
      }
  }

  @Test
  fun `adding a passkey to TOTP keeps recovery codes`() {
    enableTotpAndUseNewToken()
    val codes = persistedUser().mfaRecoveryCodes

    val result = registerAndUseNewToken(PasskeyTestAuthenticator())

    result["recoveryCodes"].assert.isEqualTo(NullNode.instance)
    persistedUser().mfaRecoveryCodes.assert.isEqualTo(codes)
  }

  @Test
  fun `removing TOTP keeps MFA on while a passkey is registered`() {
    enableTotpAndUseNewToken()
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val codes = persistedUser().mfaRecoveryCodes
    val tokenBeforeChange = AuthorizedRequestFactory.token

    tenSecondsLater {
      performAuthDelete("/v2/user/mfa/totp", mapOf("password" to PasskeysTestData.PASSWORD)).andIsOk
    }

    persistedUser().let {
      it.totpKey.assert.isNull()
      it.isMfaEnabled.assert.isTrue()
      it.mfaRecoveryCodes.assert.isEqualTo(codes)
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.PASSKEY_ADDED)
    AuthorizedRequestFactory.init(tokenBeforeChange)
    performAuthGet("/v2/user").andIsOk
  }

  @Test
  fun `deleting the last passkey after removing TOTP turns MFA off and clears recovery codes`() {
    enableTotpAndUseNewToken()
    val passkeyId = registerAndUseNewToken(PasskeyTestAuthenticator())["passkey"]["id"].asLong()
    performAuthDelete("/v2/user/mfa/totp", mapOf("password" to PasskeysTestData.PASSWORD)).andIsOk

    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk

    persistedUser().let {
      it.isMfaEnabled.assert.isFalse()
      it.mfaRecoveryCodes.assert.isEmpty()
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.MFA_DISABLED)
  }

  @Test
  fun `removing the last passkey keeps MFA on when TOTP is enabled`() {
    val passkeyId = registerAndUseNewToken(PasskeyTestAuthenticator())["passkey"]["id"].asLong()
    val codes = persistedUser().mfaRecoveryCodes
    enableTotpAndUseNewToken()

    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk
    persistedUser().let {
      it.hasPasskeys.assert.isFalse()
      it.isMfaEnabled.assert.isTrue()
      it.mfaRecoveryCodes.assert.isEqualTo(codes)
    }
  }

  @Test
  fun `enabling TOTP while passkeys keep MFA on keeps sessions and recovery codes`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val codes = persistedUser().mfaRecoveryCodes
    val tokenBeforeChange = AuthorizedRequestFactory.token

    tenSecondsLater {
      performAuthPut(
        "/v2/user/mfa/totp",
        mapOf(
          "totpKey" to TOTP_KEY_BASE32,
          "otp" to mfaService.generateStringCode(totpKey),
          "password" to PasskeysTestData.PASSWORD,
        ),
      ).andIsOk
    }

    persistedUser().let {
      it.totpKey.assert.isEqualTo(totpKey)
      it.mfaRecoveryCodes.assert.isEqualTo(codes)
    }
    notificationUtil
      .newestInAppNotification()
      .type.assert
      .isEqualTo(NotificationType.MFA_ENABLED)
    AuthorizedRequestFactory.init(tokenBeforeChange)
    performAuthGet("/v2/user").andIsOk
  }

  @Test
  fun `login requires second factor for passkey-only user and lists methods`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    performPost("/api/public/generatetoken", loginBody())
      .andIsUnauthorized
      .andAssertThatJson {
        node("code").isEqualTo("mfa_enabled")
        node("params").isArray.containsExactly("passkey")
      }
  }

  @Test
  fun `login lists totp method for totp user`() {
    performPost("/api/public/generatetoken", loginBody(PasskeysTestData.TOTP_USERNAME))
      .andIsUnauthorized
      .andAssertThatJson {
        node("code").isEqualTo("mfa_enabled")
        node("params").isArray.containsExactly("totp")
      }
  }

  @Test
  fun `logs in with passkey as second factor`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)

    val options =
      mapper.readTree(
        performPost("/api/public/mfa/passkey/authentication-options", loginBody())
          .andIsOk.andGetContentAsString,
      )
    options["options"]["rpId"].asString().assert.isEqualTo("dummy-url.com")
    options["options"]["allowCredentials"].assert.hasSize(1)
    val assertion =
      mapOf(
        "challengeId" to options["challengeId"].asString(),
        "credential" to authenticator.get(options["options"].toString()),
      )

    performPost("/api/public/generatetoken", loginBody() + ("passkey" to assertion)).andIsOk.andAssertThatJson {
      node("accessToken").isString.satisfies({ token ->
        jwtService.validateToken(token).assert.matches({
          it.isSuperToken
        }, "super token")
      })
    }
    performPost("/api/public/generatetoken", loginBody() + ("passkey" to assertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `login passkey options require valid password`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    performPost(
      "/api/public/mfa/passkey/authentication-options",
      mapOf("username" to user.username, "password" to "wrong"),
    ).andIsUnauthorized.andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `login passkey options fail for user without passkeys`() {
    performPost("/api/public/mfa/passkey/authentication-options", loginBody())
      .andIsBadRequest
      .andHasErrorMessage(Message.NO_PASSKEYS_REGISTERED)
  }

  @Test
  fun `passkey assertion for login challenge cannot be used by another user`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    val options =
      mapper.readTree(
        performPost("/api/public/mfa/passkey/authentication-options", loginBody()).andIsOk.andGetContentAsString,
      )
    val assertion =
      mapOf(
        "challengeId" to options["challengeId"].asString(),
        "credential" to authenticator.get(options["options"].toString()),
      )

    userAccount = testData.otherUser
    registerAndUseNewToken(PasskeyTestAuthenticator())
    performPost("/api/public/generatetoken", loginBody(testData.otherUser.username) + ("passkey" to assertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `recovery code works for passkey-only user`() {
    val code = registerAndUseNewToken(PasskeyTestAuthenticator())["recoveryCodes"][0].asString()
    performPost("/api/public/generatetoken", loginBody() + ("otp" to code)).andIsOk
    performPost("/api/public/generatetoken", loginBody() + ("otp" to code))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_OTP_CODE)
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
    registerAndUseNewToken(PasskeyTestAuthenticator())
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
  fun `assertion with user handle of someone else fails`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    val assertion = assertion(authenticator)
    val credential = assertion["credential"] as Map<*, *>
    val response = credential["response"] as Map<*, *>
    val tampered =
      assertion + ("credential" to credential + ("response" to response + ("userHandle" to randomBase64Url())))

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `assertion with credential id that is not base64url fails`() {
    val authenticator = PasskeyTestAuthenticator()
    registerAndUseNewToken(authenticator)
    val assertion = assertion(authenticator)
    val tampered = assertion + ("credential" to (assertion["credential"] as Map<*, *>) + ("id" to "not base64url!"))

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `assertion without credential is rejected by request validation`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val challengeId = authenticationOptions()["challengeId"].asString()

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to mapOf("challengeId" to challengeId)))
      .andIsBadRequest
  }

  @Test
  fun `assertion without credential or response fails in the service`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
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
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val secondHandle = registrationOptions()["options"]["user"]["id"].asString()

    userAccount = testData.otherUser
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
  fun `passkey-only user regenerates recovery codes with password`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())
    val codes = persistedUser().mfaRecoveryCodes

    performAuthPut("/v2/user/mfa/recovery", mapOf("password" to "wrong")).andIsForbidden
    val regenerated =
      performAuthPut("/v2/user/mfa/recovery", mapOf("password" to PasskeysTestData.PASSWORD))
        .andIsOk
        .getContent<List<String>>()

    regenerated.assert.hasSize(10).isNotEqualTo(codes)
    persistedUser().mfaRecoveryCodes.assert.isEqualTo(regenerated)
  }

  @Test
  fun `passkey-only user cannot disable TOTP`() {
    registerAndUseNewToken(PasskeyTestAuthenticator())

    performAuthDelete("/v2/user/mfa/totp", mapOf("password" to PasskeysTestData.PASSWORD))
      .andIsBadRequest
      .andHasErrorMessage(Message.MFA_NOT_ENABLED)
    persistedUser().isMfaEnabled.assert.isTrue()
  }

  private fun randomBase64Url(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })
}
