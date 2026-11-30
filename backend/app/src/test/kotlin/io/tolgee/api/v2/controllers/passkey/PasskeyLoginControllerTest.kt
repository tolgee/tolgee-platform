package io.tolgee.api.v2.controllers.passkey

import com.webauthn4j.data.client.Origin
import io.tolgee.configuration.tolgee.AuthenticationProperties
import io.tolgee.constants.Message
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserDisabledBy
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.time.Duration

class PasskeyLoginControllerTest : AbstractPasskeyTest() {
  @Autowired
  private lateinit var authenticationProperties: AuthenticationProperties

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
    userAccountService.disable(user.id, UserDisabledBy.ADMIN)

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.USER_ACCOUNT_DISABLED)
  }

  @Test
  fun `managed account is refused`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    executeInNewTransaction {
      userAccountService.get(user.id).let {
        it.accountType = UserAccount.AccountType.MANAGED
        userAccountService.save(it)
      }
    }

    performPost("/api/public/passkey/login", loginAssertion(authenticator))
      .andIsUnauthorized
      .andHasErrorMessage(Message.OPERATION_UNAVAILABLE_FOR_ACCOUNT_TYPE)
  }

  @Test
  fun `refused when native authentication is disabled`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    val nativeEnabled = authenticationProperties.nativeEnabled
    authenticationProperties.nativeEnabled = false
    try {
      performPost("/api/public/passkey/authentication-options", null)
        .andIsUnauthorized
        .andHasErrorMessage(Message.NATIVE_AUTHENTICATION_DISABLED)
      performPost("/api/public/passkey/login", assertion)
        .andIsUnauthorized
        .andHasErrorMessage(Message.NATIVE_AUTHENTICATION_DISABLED)
    } finally {
      authenticationProperties.nativeEnabled = nativeEnabled
    }
  }

  @Test
  fun `refused when passkeys become unavailable`() {
    val authenticator = PasskeyTestAuthenticator()
    register(authenticator)
    val assertion = loginAssertion(authenticator)
    val original = tolgeeProperties.frontEndUrl
    tolgeeProperties.frontEndUrl = null
    try {
      performPost("/api/public/passkey/login", assertion)
        .andIsUnauthorized
        .andHasErrorMessage(Message.PASSKEYS_NOT_AVAILABLE)
    } finally {
      tolgeeProperties.frontEndUrl = original
    }
  }

  @Test
  fun `body without credential is rejected by request validation`() {
    performPost("/api/public/passkey/login", mapOf("challengeId" to loginOptions()["challengeId"].asString()))
      .andIsBadRequest
  }

  private fun login(assertion: Map<String, Any?>): String {
    val response: JsonNode =
      mapper.readTree(performPost("/api/public/passkey/login", assertion).andIsOk.andGetContentAsString)
    response["tokenType"].asString().assert.isEqualTo("Bearer")
    return response["accessToken"].asString()
  }
}
