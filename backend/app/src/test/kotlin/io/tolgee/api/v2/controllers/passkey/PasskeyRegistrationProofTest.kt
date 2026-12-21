package io.tolgee.api.v2.controllers.passkey

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class PasskeyRegistrationProofTest : AbstractPasskeyTest() {
  @Test
  fun `wrong or missing password is refused and creates no challenge`() {
    listOf(
      mapOf("password" to "not the password"),
      mapOf("password" to ""),
      mapOf("password" to null),
      emptyMap(),
    ).forEach { proof ->
      performAuthPost(REGISTRATION_OPTIONS_URL, proof)
        .andIsForbidden
        .andHasErrorMessage(Message.BAD_CREDENTIALS)
    }
    challengeCount(user).assert.isEqualTo(0)
    persistedUser().webauthnUserHandle.assert.isNull()
  }

  @Test
  fun `request without a body is refused`() {
    performAuthPost(REGISTRATION_OPTIONS_URL, null).andIsBadRequest
    challengeCount(user).assert.isEqualTo(0)
  }

  @Test
  fun `a super token is not a proof`() {
    refreshJwtToken()
    performAuthPost(REGISTRATION_OPTIONS_URL, emptyMap<String, Any>())
      .andIsForbidden
      .andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `password is enough for a user without TOTP, even with a non-super token`() {
    useNonSuperToken()
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD)).andIsOk
    challengeCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `TOTP user needs a code with the password`() {
    loginAs(testData.totpUser)

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD))
      .andIsForbidden
      .andHasErrorMessage(Message.MFA_ENABLED)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to ""))
      .andIsForbidden
      .andHasErrorMessage(Message.MFA_ENABLED)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to wrongOtp()))
      .andIsForbidden
      .andHasErrorMessage(Message.INVALID_OTP_CODE)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to "12345"))
      .andIsForbidden
      .andHasErrorMessage(Message.INVALID_OTP_CODE)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to "not the password", "otp" to validOtp()))
      .andIsForbidden
      .andHasErrorMessage(Message.BAD_CREDENTIALS)
    challengeCount(testData.totpUser).assert.isEqualTo(0)
  }

  @Test
  fun `TOTP user gets options with password and code, and the code cannot be replayed`() {
    loginAs(testData.totpUser)
    val proof = mapOf("password" to PASSWORD, "otp" to validOtp())

    performAuthPost(REGISTRATION_OPTIONS_URL, proof).andIsOk
    challengeCount(testData.totpUser).assert.isEqualTo(1)

    performAuthPost(REGISTRATION_OPTIONS_URL, proof)
      .andIsForbidden
      .andHasErrorMessage(Message.OTP_CODE_ALREADY_USED)
    challengeCount(testData.totpUser).assert.isEqualTo(1)
  }

  @Test
  fun `code already used for a sensitive operation is reported as used and the next code is accepted`() {
    loginAs(testData.totpUser)
    val otp = validOtp()
    performAuthPost("/v2/user/generate-super-token", mapOf("otp" to otp)).andIsOk

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to otp))
      .andIsForbidden
      .andHasErrorMessage(Message.OTP_CODE_ALREADY_USED)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to wrongOtp()))
      .andIsForbidden
      .andHasErrorMessage(Message.INVALID_OTP_CODE)
    challengeCount(testData.totpUser).assert.isEqualTo(0)

    val nextOtp = mfaService.generateStringCode(PasskeysTestData.TOTP_KEY, timeSlotOffset = 1)
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to nextOtp)).andIsOk
    challengeCount(testData.totpUser).assert.isEqualTo(1)
  }

  @Test
  fun `replayed code keeps the errors of the sensitive operation and MFA endpoints`() {
    loginAs(testData.totpUser)
    val otp = validOtp()
    performAuthPost("/v2/user/generate-super-token", mapOf("otp" to otp)).andIsOk

    performAuthPost("/v2/user/generate-super-token", mapOf("otp" to otp))
      .andHasErrorMessage(Message.INVALID_OTP_CODE)
  }

  @Test
  fun `recovery code is not accepted and stays unused`() {
    loginAs(testData.totpUser)

    performAuthPost(
      REGISTRATION_OPTIONS_URL,
      mapOf("password" to PASSWORD, "otp" to PasskeysTestData.RECOVERY_CODE),
    ).andIsForbidden.andHasErrorMessage(Message.INVALID_OTP_CODE)

    challengeCount(testData.totpUser).assert.isEqualTo(0)
    persistedUser(testData.totpUser.id).mfaRecoveryCodes.assert.containsExactly(PasskeysTestData.RECOVERY_CODE)
  }

  @Test
  fun `user with a passkey adds another one with the password`() {
    register(PasskeyTestAuthenticator())
    useNonSuperToken()

    registerWithProof(mapOf("password" to PASSWORD))

    passkeyCount(user).assert.isEqualTo(2)
  }

  @Test
  fun `TOTP user with a passkey adds another one with the password and a code`() {
    loginAs(testData.totpUser)
    register(PasskeyTestAuthenticator())
    resetTotpReplayProtection()
    useNonSuperToken()

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD))
      .andIsForbidden
      .andHasErrorMessage(Message.MFA_ENABLED)
    registerWithProof(mapOf("password" to PASSWORD, "otp" to validOtp()))

    passkeyCount(testData.totpUser).assert.isEqualTo(2)
  }

  @Test
  fun `assertion of an existing passkey alone is not a proof`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = stepUpAssertion(authenticator)
    val challengesBefore = challengeCount(user)

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("passkey" to assertion))
      .andIsForbidden
      .andHasErrorMessage(Message.BAD_CREDENTIALS)

    challengeCount(user).assert.isEqualTo(challengesBefore)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion)).andIsOk
  }

  @Test
  fun `assertion of an existing passkey does not replace the 2FA code`() {
    loginAs(testData.totpUser)
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    performAuthPost(
      REGISTRATION_OPTIONS_URL,
      mapOf("password" to PASSWORD, "passkey" to stepUpAssertion(authenticator)),
    ).andIsForbidden.andHasErrorMessage(Message.MFA_ENABLED)
  }

  @Test
  fun `sign-in assertion is not a proof`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("passkey" to loginAssertion(authenticator)))
      .andIsForbidden
      .andHasErrorMessage(Message.BAD_CREDENTIALS)
  }

  @Test
  fun `registers without a super token given a challenge obtained with a proof`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    useNonSuperToken()

    performAuthPost("/v2/user/passkeys", body).andIsOk
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `cannot register without passing the proof first`() {
    register(PasskeyTestAuthenticator())
    val credential = PasskeyTestAuthenticator().create(registrationOptions()["options"].toString())

    listOf(
      "00000000-0000-0000-0000-000000000000",
      stepUpOptions()["challengeId"].asString(),
      loginOptions()["challengeId"].asString(),
    ).forEach { challengeId ->
      performAuthPost("/v2/user/passkeys", mapOf("challengeId" to challengeId, "credential" to credential))
        .andIsBadRequest
        .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
    }
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `admin impersonating a user cannot get options, register or delete`() {
    val body = registrationBody(PasskeyTestAuthenticator())
    val passkeyId = register(PasskeyTestAuthenticator())["id"].asLong()
    val challengesBefore = challengeCount(user)
    impersonateUserAsAdmin()

    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD))
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)
    performAuthPost("/v2/user/passkeys/authentication-options", null)
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)
    performAuthPost("/v2/user/passkeys", body)
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)
    performAuthDelete("/v2/user/passkeys/$passkeyId")
      .andIsForbidden
      .andHasErrorMessage(Message.OPERATION_NOT_PERMITTED)

    passkeyCount(user).assert.isEqualTo(1)
    challengeCount(user).assert.isEqualTo(challengesBefore)

    loginAs(user)
    performAuthPost("/v2/user/passkeys", body).andIsOk
  }

  private fun registerWithProof(proof: Map<String, Any?>) {
    val options = mapper.readTree(performAuthPost(REGISTRATION_OPTIONS_URL, proof).andIsOk.andGetContentAsString)
    val credential = PasskeyTestAuthenticator().create(options["options"].toString())
    performAuthPost(
      "/v2/user/passkeys",
      mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential),
    ).andIsOk
  }

  private fun validOtp() = mfaService.generateStringCode(PasskeysTestData.TOTP_KEY)

  private fun wrongOtp(): String {
    val acceptedCodes = (-1L..1L).map { mfaService.generateStringCode(PasskeysTestData.TOTP_KEY, it) }
    return listOf("000000", "000001", "000002", "000003").first { it !in acceptedCodes }
  }
}
