package io.tolgee.api.v2.controllers.passkey

import io.tolgee.api.v2.controllers.UserPasskeyController
import io.tolgee.constants.Message
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsConflict
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.model.UserAccount
import io.tolgee.model.passkey.WebauthnChallengeType
import io.tolgee.security.ratelimit.RateLimited
import io.tolgee.service.security.passkey.PasskeyService
import io.tolgee.service.security.passkey.WebauthnChallengeService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.time.Duration

class PasskeyHardeningTest : AbstractPasskeyTest() {
  @Test
  fun `passkeys are unavailable when native authentication is disabled`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val registrationBody = registrationBody(PasskeyTestAuthenticator())
    val stepUpAssertion = stepUpAssertion(authenticator)

    withAuthenticationProperties({ nativeEnabled = false }) {
      performGet("/api/public/configuration").andIsOk.andAssertThatJson {
        node("passkeysEnabled").isEqualTo(false)
      }
      assertManagementEndpointsRefuse(registrationBody, stepUpAssertion)
    }

    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("passkeysEnabled").isEqualTo(true)
    }
    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `passkeys are unavailable when authentication is disabled`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val registrationBody = registrationBody(PasskeyTestAuthenticator())
    val stepUpAssertion = stepUpAssertion(authenticator)
    val loginAssertion = loginAssertion(authenticator)
    executeInNewTransaction {
      val account = userAccountService.get(user.id)
      account.isInitialUser = true
      userAccountService.save(account)
    }

    withAuthenticationProperties({ enabled = false }) {
      performGet("/api/public/configuration").andIsOk.andAssertThatJson {
        node("passkeysEnabled").isEqualTo(false)
      }
      performPost("/api/public/passkey/authentication-options", null)
        .andIsConflict
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
      performPost("/api/public/passkey/login", loginAssertion)
        .andIsUnauthorized
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
      assertManagementEndpointsRefuse(registrationBody, stepUpAssertion)
    }

    passkeyCount(user).assert.isEqualTo(1)
  }

  @Test
  fun `oversized request fields are rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val registration = registrationBody(PasskeyTestAuthenticator())
    val assertion = stepUpAssertion(authenticator)

    listOf(
      registration + ("challengeId" to "a".repeat(37)),
      registration.withCredentialField("id", "a".repeat(1401)),
      registration.withCredentialField("rawId", "a".repeat(1401)),
      registration.withCredentialField("type", "a".repeat(33)),
      registration.withResponseField("clientDataJSON", "a".repeat(8193)),
      registration.withResponseField("attestationObject", "a".repeat(88_001)),
      registration.withResponseField("transports", List(11) { "usb" }),
      registration.withResponseField("transports", listOf("a".repeat(33))),
      registration.withResponseField("transports", listOf("usb", null)),
    ).forEach { performAuthPost("/v2/user/passkeys", it).andIsBadRequest }

    val oversizedAssertions =
      listOf(
        assertion + ("challengeId" to "a".repeat(37)),
        assertion.withCredentialField("id", "a".repeat(1401)),
        assertion.withCredentialField("rawId", "a".repeat(1401)),
        assertion.withResponseField("clientDataJSON", "a".repeat(8193)),
        assertion.withResponseField("authenticatorData", "a".repeat(4097)),
        assertion.withResponseField("signature", "a".repeat(4097)),
        assertion.withResponseField("userHandle", "a".repeat(201)),
      )
    oversizedAssertions.forEach {
      performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to it)).andIsBadRequest
      performPost("/api/public/passkey/login", it).andIsBadRequest
    }
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to "a".repeat(1001))).andIsBadRequest
    performAuthPost(REGISTRATION_OPTIONS_URL, mapOf("password" to PASSWORD, "otp" to "1".repeat(51))).andIsBadRequest

    performAuthPost("/v2/user/passkeys", registration).andIsOk
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertion)).andIsOk
  }

  @Test
  fun `missing transports are accepted`() {
    performAuthPost(
      "/v2/user/passkeys",
      registrationBody(PasskeyTestAuthenticator()).withoutResponseField("transports"),
    ).andIsOk
    performAuthPost(
      "/v2/user/passkeys",
      registrationBody(PasskeyTestAuthenticator()).withResponseField("transports", null),
    ).andIsOk

    passkeyRepository.findAllByUserAccountId(user.id).forEach { it.transports.assert.isEmpty() }
  }

  @Test
  fun `the 21st passkey is refused`() {
    val pendingBody = registrationBody(PasskeyTestAuthenticator())
    repeat(PasskeyService.MAX_PASSKEYS_PER_USER) { register(PasskeyTestAuthenticator()) }
    val challengesBefore = challengeCount(user)

    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof())
      .andIsBadRequest
      .andHasErrorMessage(Message.TOO_MANY_PASSKEYS)
    challengeCount(user).assert.isEqualTo(challengesBefore)
    performAuthPost("/v2/user/passkeys", pendingBody)
      .andIsBadRequest
      .andHasErrorMessage(Message.TOO_MANY_PASSKEYS)
    passkeyCount(user).assert.isEqualTo(20L)

    val firstId = passkeyRepository.findAllByUserAccountId(user.id).first().id
    performAuthDelete("/v2/user/passkeys/$firstId").andIsOk
    register(PasskeyTestAuthenticator())
    passkeyCount(user).assert.isEqualTo(20L)
  }

  @Test
  fun `only the newest step-up challenges of a user stay usable`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val limit = WebauthnChallengeService.MAX_LIVE_PER_USER_AND_TYPE

    val assertions =
      (0..limit).map {
        moveCurrentDate(Duration.ofSeconds(1))
        stepUpAssertion(authenticator)
      }

    challengeCount(user, WebauthnChallengeType.AUTHENTICATION).assert.isEqualTo(limit)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertions.first()))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertions[1])).andIsOk
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to assertions.last())).andIsOk
  }

  @Test
  fun `only the newest registration challenges of a user stay usable`() {
    val limit = WebauthnChallengeService.MAX_LIVE_PER_USER_AND_TYPE
    loginAs(testData.otherUser)
    val othersBody = registrationBody(PasskeyTestAuthenticator())
    loginAs(user)

    val bodies =
      (0..limit).map {
        moveCurrentDate(Duration.ofSeconds(1))
        registrationBody(PasskeyTestAuthenticator())
      }

    challengeCount(user, WebauthnChallengeType.REGISTRATION).assert.isEqualTo(limit)
    performAuthPost("/v2/user/passkeys", bodies.first())
      .andIsBadRequest
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
    performAuthPost("/v2/user/passkeys", bodies[1]).andIsOk
    performAuthPost("/v2/user/passkeys", bodies.last()).andIsOk

    loginAs(testData.otherUser)
    performAuthPost("/v2/user/passkeys", othersBody).andIsOk
  }

  @Test
  fun `only the newest sign-in challenges of all callers are kept`() {
    val limit = WebauthnChallengeService.MAX_LIVE_UNBOUND_PER_TYPE
    deleteUnboundChallenges()
    try {
      executeInNewTransaction {
        entityManager
          .createNativeQuery(
            """
            insert into webauthn_challenge (id, challenge, type, expires_at, created_at, updated_at)
            select 'filler-' || n, '\x00', 'LOGIN', now() + interval '1 minute' + n * interval '1 millisecond',
              now(), now()
            from generate_series(1, :count) n
            """,
          ).setParameter("count", limit)
          .executeUpdate()
      }
      val authenticator = PasskeyTestAuthenticator()
      register(authenticator)
      val stepUpAssertion = stepUpAssertion(authenticator)

      val loginAssertion = loginAssertion(authenticator)

      challengeRepository.countUnbound(WebauthnChallengeType.LOGIN).assert.isEqualTo(limit.toLong())
      challengeRepository.existsById("filler-1").assert.isFalse()
      challengeRepository.existsById("filler-2").assert.isTrue()
      performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion)).andIsOk
      performPost("/api/public/passkey/login", loginAssertion).andIsOk
    } finally {
      deleteUnboundChallenges()
    }
  }

  @Test
  fun `the challenge cap is counted per type`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val registrationBody = registrationBody(PasskeyTestAuthenticator())

    repeat(WebauthnChallengeService.MAX_LIVE_PER_USER_AND_TYPE + 1) { stepUpOptions() }

    performAuthPost("/v2/user/passkeys", registrationBody).andIsOk
  }

  @Test
  fun `registration options and step-up options carry the authentication rate limit`() {
    listOf("getPasskeyRegistrationOptions", "getPasskeyAuthenticationOptions").forEach { name ->
      UserPasskeyController::class.java.methods
        .single { it.name == name }
        .getAnnotation(RateLimited::class.java)
        .assert
        .matches({ it != null && it.isAuthentication && it.limit == 5 }, "authentication rate limit of 5 per second")
    }
  }

  private fun assertManagementEndpointsRefuse(
    registrationBody: Map<String, Any?>,
    stepUpAssertion: Map<String, Any?>,
  ) {
    val challengesBefore = challengeCount(user)
    performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof())
      .andIsConflict
      .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    performAuthPost("/v2/user/passkeys", registrationBody)
      .andIsConflict
      .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    performAuthPost("/v2/user/passkeys/authentication-options", null)
      .andIsConflict
      .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    performAuthPost("/v2/user/generate-super-token", mapOf("passkey" to stepUpAssertion))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    challengeCount(user).assert.isEqualTo(challengesBefore)
  }

  private fun deleteUnboundChallenges() {
    executeInNewTransaction {
      entityManager.createNativeQuery("delete from webauthn_challenge where user_account_id is null").executeUpdate()
    }
  }

  private fun challengeCount(
    account: UserAccount,
    type: WebauthnChallengeType,
  ) = challengeRepository.findAll().count { it.userAccount?.id == account.id && it.type == type }

  @Suppress("UNCHECKED_CAST")
  private fun Map<String, Any?>.withCredentialField(
    field: String,
    value: Any?,
  ): Map<String, Any?> = this + ("credential" to (this["credential"] as Map<String, Any?>) + (field to value))
}
