package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.data.client.Origin
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.dtos.security.passkey.PasskeyAssertionCredentialDto
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.exceptions.AuthenticationException
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.service.security.passkey.PasskeyService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired

class PasskeySuperTokenTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var passkeyService: PasskeyService

  @Test
  fun `step-up assertion is rejected when passkeys become unavailable`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = stepUpAssertion(authenticator)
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

    val assertion = stepUpAssertion(authenticator)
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
    resetTotpReplayProtection()
    useNonSuperToken()

    performAuthPost("/v2/user/generate-super-token", mapOf("password" to PASSWORD))
      .andIsUnauthorized
      .andHasErrorMessage(Message.MFA_ENABLED)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion(authenticator))).andIsOk
    performAuthPost(
      "/v2/user/generate-super-token",
      mapOf("otp" to mfaService.generateStringCode(PasskeysTestData.TOTP_KEY)),
    ).andIsOk
  }

  @Test
  fun `step-up with passkey of another user fails`() {
    val othersAuthenticator = PasskeyTestAuthenticator()
    register(othersAuthenticator)
    val othersAssertionCredential = stepUpAssertion(othersAuthenticator)["credential"]

    loginAs(testData.otherUser)
    register(PasskeyTestAuthenticator())
    val ownChallengeId = stepUpOptions()["challengeId"].asString()

    performAuthPost(
      "/v2/user/generate-super-token",
      mapOf("passkey" to mapOf("challengeId" to ownChallengeId, "credential" to othersAssertionCredential)),
    ).andIsUnauthorized.andHasErrorMessage(Message.PASSKEY_NOT_FOUND)
  }

  @Test
  fun `step-up with a deleted passkey reports that the passkey was not found`() {
    val authenticator = PasskeyTestAuthenticator()
    val passkeyId = register(authenticator)["id"].asLong()
    register(PasskeyTestAuthenticator())
    val assertion = stepUpAssertion(authenticator)
    performAuthDelete("/v2/user/passkeys/$passkeyId").andIsOk

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_NOT_FOUND)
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

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion without user verification fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val options = stepUpOptions()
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
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion(authenticator))).andIsOk
    authenticator.authenticator.isCountUpEnabled = false

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion(authenticator)))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion with user handle of someone else fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val tampered = stepUpAssertion(authenticator).withResponseField("userHandle", randomBase64Url())

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion with credential id that is not base64url fails`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = stepUpAssertion(authenticator)
    val tampered = assertion + ("credential" to (assertion["credential"] as Map<*, *>) + ("id" to "not base64url!"))

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to tampered))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `step-up assertion without credential is rejected by request validation`() {
    register(PasskeyTestAuthenticator())
    val challengeId = stepUpOptions()["challengeId"].asString()

    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to mapOf("challengeId" to challengeId)))
      .andIsBadRequest
  }

  @Test
  fun `assertion without credential or response fails in the service`() {
    register(PasskeyTestAuthenticator())
    val withoutCredential = PasskeyAssertionDto(challengeId = stepUpOptions()["challengeId"].asString())
    val withoutResponse =
      PasskeyAssertionDto(
        challengeId = stepUpOptions()["challengeId"].asString(),
        credential = PasskeyAssertionCredentialDto(id = randomBase64Url()),
      )

    listOf(withoutCredential, withoutResponse).forEach { assertion ->
      assertThrows<AuthenticationException> { passkeyService.verifyAssertion(persistedUser(), assertion) }
        .assert
        .matches({ it.tolgeeMessage == Message.INVALID_PASSKEY }, "INVALID_PASSKEY")
    }
  }

  @Test
  fun `step-up assertion without user handle succeeds`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    useNonSuperToken()

    val withoutHandle = stepUpAssertion(authenticator).withoutResponseField("userHandle")
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to withoutHandle)).andIsOk

    val emptyHandle = stepUpAssertion(authenticator).withResponseField("userHandle", "")
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to emptyHandle)).andIsOk
  }
}
