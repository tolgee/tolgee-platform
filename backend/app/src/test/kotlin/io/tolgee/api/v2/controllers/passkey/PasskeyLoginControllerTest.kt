package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.data.client.Origin
import io.tolgee.constants.Message
import io.tolgee.dtos.security.passkey.PasskeyAssertionDto
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserDisabledBy
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.AuthAuditEventRepository
import io.tolgee.repository.UserSessionRepository
import io.tolgee.service.security.passkey.PasskeyAuthenticationService
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class PasskeyLoginControllerTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var passkeyAuthenticationService: PasskeyAuthenticationService

  @Autowired
  private lateinit var userSessionRepository: UserSessionRepository

  @Autowired
  private lateinit var authAuditEventRepository: AuthAuditEventRepository

  @Test
  fun `returns sign-in options not bound to any credential`() {
    performPost("/api/public/passkey/authentication-options", null).andIsOk.andAssertThatJson {
      node("challengeId").isString.isNotEmpty
      node("options.challenge").isString.isNotEmpty
      node("options.rpId").isEqualTo("dummy-url.com")
      node("options.timeout").isEqualTo(300000)
      node("options.userVerification").isEqualTo("required")
      node("options.allowCredentials").isArray.isEmpty()
    }
  }

  @Test
  fun `signs in with a passkey and gets a super token`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    val token = login(loginAssertion(authenticator))

    jwtService.validateToken(token).let {
      it.assert.matches({ auth -> auth.isSuperToken }, "super token")
      it.principal.id.assert
        .isEqualTo(user.id)
    }
    passkeyRepository.findAllByUserAccountId(user.id).single().let {
      it.lastUsedAt.assert.isNotNull
      it.signCount.assert.isGreaterThan(0)
    }
    AuthorizedRequestFactory.init(token)
    performAuthGet("/v2/user").andIsOk.andAssertThatJson {
      node("username").isEqualTo(user.username)
    }
  }

  @Test
  fun `TOTP user signs in with a passkey without a code`() {
    loginAs(testData.totpUser)
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    val token = login(loginAssertion(authenticator))

    jwtService
      .validateToken(token)
      .principal.id.assert
      .isEqualTo(testData.totpUser.id)
  }

  @Test
  fun `signs in the owner of the passkey among several users`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    loginAs(testData.otherUser)
    val othersAuthenticator = PasskeyTestAuthenticator()
    register(othersAuthenticator)

    jwtService.validateToken(login(loginAssertion(othersAuthenticator))).principal.id.assert.isEqualTo(
      testData.otherUser.id,
    )
    jwtService
      .validateToken(login(loginAssertion(authenticator)))
      .principal.id.assert
      .isEqualTo(user.id)
  }

  @Test
  fun `unknown credential is reported as not found`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    executeInNewTransaction {
      passkeyRepository.deleteAll(passkeyRepository.findAllByUserAccountId(user.id))
    }

    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_NOT_FOUND)
  }

  @Test
  fun `a passkey sign-in starts a passkey session`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    val token = login(loginAssertion(authenticator))

    userSessionRepository
      .findByDeviceId(jwtService.validateToken(token).deviceId!!)!!
      .type.assert
      .isEqualTo(UserSessionType.LOGIN_PASSKEY)
  }

  @Test
  fun `a failed passkey sign-in is recorded with its reason`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    executeInNewTransaction {
      passkeyRepository.deleteAll(passkeyRepository.findAllByUserAccountId(user.id))
    }

    performPost("/api/public/passkey/login", assertion).andIsUnauthorized

    authAuditEventRepository
      .findAll()
      .single { it.type == AuthAuditEventType.LOGIN_FAILED_PASSKEY }
      .data!!["reason"]
      .assert
      .isEqualTo(Message.PASSKEY_NOT_FOUND.name)
  }

  @Test
  fun `missing user handle is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    listOf(
      loginAssertion(authenticator).withoutResponseField("userHandle"),
      loginAssertion(authenticator).withResponseField("userHandle", null),
      loginAssertion(authenticator).withResponseField("userHandle", ""),
    ).forEach {
      performPost("/api/public/passkey/login", it)
        .andIsUnauthorized
        .andHasErrorMessage(Message.INVALID_PASSKEY)
    }
  }

  @Test
  fun `user handle of another user is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    loginAs(testData.otherUser)
    val othersHandle = registrationOptions()["options"]["user"]["id"].asString()

    performPost(
      "/api/public/passkey/login",
      loginAssertion(authenticator).withResponseField("userHandle", othersHandle),
    ).andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `assertion without user verification is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val options = loginOptions()
    val assertion = assertionFor(authenticator, options, withoutUserVerification(options["options"].toString()))
    PasskeyTestAuthenticator.isUserVerifiedAssertion(assertion["credential"]).assert.isFalse()

    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `replayed challenge is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    login(assertion)

    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `challenge is consumed by a failed attempt`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)

    performPost("/api/public/passkey/login", assertion.withResponseField("userHandle", randomBase64Url()))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `expired challenge is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    moveCurrentDate(Duration.ofMinutes(6))

    performPost("/api/public/passkey/login", assertion)
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `step-up challenge cannot be used to sign in`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)

    performPost("/api/public/passkey/login", stepUpAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.PASSKEY_CHALLENGE_EXPIRED)
  }

  @Test
  fun `assertion from another origin is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    authenticator.clientPlatform.origin = Origin("https://evil.example.com")

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `regressed sign counter is rejected`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    login(loginAssertion(authenticator))
    authenticator.authenticator.isCountUpEnabled = false

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `disabled account is refused`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val signCount = storedPasskey().signCount
    userAccountService.disable(user.id, UserDisabledBy.ADMIN)

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.USER_ACCOUNT_DISABLED)
    assertPasskeyUseNotRecorded(signCount)
  }

  @Test
  fun `managed account is refused`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val signCount = storedPasskey().signCount
    executeInNewTransaction {
      userAccountService.get(user.id).let {
        it.accountType = UserAccount.AccountType.MANAGED
        userAccountService.save(it)
      }
    }

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
    assertPasskeyUseNotRecorded(signCount)
  }

  @Test
  fun `disabled account is not revealed by an invalid assertion`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    userAccountService.disable(user.id, UserDisabledBy.ADMIN)
    authenticator.clientPlatform.origin = Origin("https://evil.example.com")

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.INVALID_PASSKEY)
  }

  @Test
  fun `overlapping sign-ins do not move the stored sign counter backward`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val signCount = storedPasskey().signCount
    val earlier = assertionDto(loginAssertion(authenticator))
    val later = assertionDto(loginAssertion(authenticator))

    val laterSignIn =
      executeInNewTransaction {
        passkeyAuthenticationService.verifyLoginAssertion(earlier)
        CompletableFuture
          .runAsync { passkeyAuthenticationService.verifyLoginAssertion(later) }
          .also { runCatching { it.get(1, TimeUnit.SECONDS) } }
      }
    laterSignIn.get(10, TimeUnit.SECONDS)

    storedPasskey().signCount.assert.isEqualTo(signCount + 2)
  }

  @Test
  fun `refused when native authentication is disabled`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    withAuthenticationProperties({ nativeEnabled = false }) {
      performPost("/api/public/passkey/authentication-options", null)
        .andIsUnauthorized
        .andHasErrorMessage(Message.NATIVE_AUTHENTICATION_DISABLED)
      performPost("/api/public/passkey/login", assertion)
        .andIsUnauthorized
        .andHasErrorMessage(Message.NATIVE_AUTHENTICATION_DISABLED)
    }
  }

  @Test
  fun `refused when passkeys become unavailable`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    withFrontEndUrl(null) {
      performPost("/api/public/passkey/login", assertion)
        .andIsUnauthorized
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    }
  }

  @Test
  fun `body without credential is rejected by request validation`() {
    performPost("/api/public/passkey/login", mapOf("challengeId" to loginOptions()["challengeId"].asString()))
      .andIsBadRequest
  }

  private fun storedPasskey() = passkeyRepository.findAllByUserAccountId(user.id).single()

  private fun assertPasskeyUseNotRecorded(signCountBefore: Long) {
    storedPasskey().let {
      it.lastUsedAt.assert.isNull()
      it.signCount.assert.isEqualTo(signCountBefore)
    }
  }

  private fun assertionDto(assertion: Map<String, Any?>) =
    mapper.convertValue(assertion, PasskeyAssertionDto::class.java)

  private fun login(assertion: Map<String, Any?>): String {
    val response: JsonNode =
      mapper.readTree(performPost("/api/public/passkey/login", assertion).andIsOk.andGetContentAsString)
    response["tokenType"].asString().assert.isEqualTo("Bearer")
    return response["accessToken"].asString()
  }
}
