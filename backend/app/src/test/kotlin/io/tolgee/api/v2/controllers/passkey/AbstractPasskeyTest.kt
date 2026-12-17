package io.tolgee.api.v2.controllers.passkey

import io.tolgee.configuration.tolgee.AuthenticationProperties
import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.repository.passkey.WebauthnChallengeRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.security.SecureRandom
import java.util.Base64
import java.util.Date

abstract class AbstractPasskeyTest : AuthorizedControllerTest() {
  @Autowired
  protected lateinit var notificationUtil: NotificationTestUtil

  @Autowired
  protected lateinit var passkeyRepository: UserPasskeyRepository

  @Autowired
  protected lateinit var challengeRepository: WebauthnChallengeRepository

  protected lateinit var testData: PasskeysTestData
  protected lateinit var user: UserAccount

  @BeforeEach
  fun setUpPasskeyTestData() {
    notificationUtil.init()
    testData = PasskeysTestData()
    testDataService.saveTestData(testData.root)
    user = testData.user
    userAccount = user
  }

  @AfterEach
  fun cleanPasskeyTestData() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  /**
   * Revocation compares whole seconds, so a token from the same second as the revocation would still be accepted.
   */
  protected fun tokenIssuedEarlier(userId: Long = user.id): String {
    val current = AuthorizedRequestFactory.token
    setForcedDate(Date(System.currentTimeMillis() - 10_000))
    val earlier = jwtService.emitToken(userId, type = UserSessionType.TEST, isSuper = true)
    clearForcedDate()
    AuthorizedRequestFactory.init(current)
    return earlier
  }

  protected fun useNonSuperToken() {
    AuthorizedRequestFactory.init(jwtService.emitToken(userAccount!!.id, type = UserSessionType.TEST, isSuper = false))
  }

  protected fun persistedUser(userId: Long = user.id): UserAccount = userAccountService.get(userId)

  protected fun passkeyCount(user: UserAccount) = passkeyRepository.countByUserAccountId(user.id)

  protected fun registrationOptions(): JsonNode =
    mapper.readTree(performAuthPost(REGISTRATION_OPTIONS_URL, passwordProof()).andIsOk.andGetContentAsString)

  protected fun passwordProof(account: UserAccount = userAccount!!): Map<String, Any?> {
    val totpKey = account.totpKey ?: return mapOf("password" to PASSWORD)
    return mapOf("password" to PASSWORD, "otp" to mfaService.generateStringCode(totpKey))
  }

  protected fun resetTotpReplayProtection() {
    executeInNewTransaction {
      val account = userAccountService.get(userAccount!!.id)
      account.totpLastUsedTimeStep = null
      userAccountService.save(account)
    }
  }

  protected fun challengeCount(account: UserAccount) =
    challengeRepository.findAll().count { it.userAccount?.id == account.id }

  protected fun stepUpOptions(): JsonNode =
    mapper.readTree(performAuthPost("/v2/user/passkeys/authentication-options", null).andIsOk.andGetContentAsString)

  protected fun loginOptions(): JsonNode =
    mapper.readTree(performPost("/api/public/passkey/authentication-options", null).andIsOk.andGetContentAsString)

  protected fun stepUpAssertion(authenticator: PasskeyAuthenticator): Map<String, Any?> =
    assertionFor(authenticator, stepUpOptions())

  protected fun loginAssertion(authenticator: PasskeyAuthenticator): Map<String, Any?> =
    assertionFor(authenticator, loginOptions())

  protected fun assertionFor(
    authenticator: PasskeyAuthenticator,
    options: JsonNode,
    optionsJson: String = options["options"].toString(),
  ): Map<String, Any?> =
    mapOf(
      "challengeId" to options["challengeId"].asString(),
      "credential" to authenticator.get(optionsJson),
    )

  protected fun registrationBody(
    authenticator: PasskeyAuthenticator,
    name: String? = null,
  ): Map<String, Any?> {
    val options = registrationOptions()
    val credential = authenticator.create(options["options"].toString())
    return mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential, "name" to name)
  }

  protected fun register(
    authenticator: PasskeyAuthenticator,
    name: String? = null,
  ): JsonNode {
    val response = performAuthPost("/v2/user/passkeys", registrationBody(authenticator, name)).andIsOk
    return mapper.readTree(response.andGetContentAsString)
  }

  protected fun loginAs(account: UserAccount) {
    userAccount = account
  }

  protected fun impersonateUserAsAdmin() {
    loginAs(testData.adminUser)
    val token =
      performAuthGet("/v2/administration/users/${user.id}/generate-token").andIsOk.andGetContentAsString
    jwtService.validateToken(token).assert.matches(
      { it.isSuperToken && it.actingAsUserAccount?.id == testData.adminUser.id },
      "super impersonation token of the admin",
    )
    AuthorizedRequestFactory.init(token)
  }

  @Suppress("UNCHECKED_CAST")
  protected fun Map<String, Any?>.withResponseField(
    field: String,
    value: Any?,
  ): Map<String, Any?> {
    val credential = this["credential"] as Map<String, Any?>
    val response = credential["response"] as Map<String, Any?>
    return this + ("credential" to credential + ("response" to response + (field to value)))
  }

  @Suppress("UNCHECKED_CAST")
  protected fun Map<String, Any?>.withoutResponseField(field: String): Map<String, Any?> {
    val credential = this["credential"] as Map<String, Any?>
    val response = credential["response"] as Map<String, Any?>
    return this + ("credential" to credential + ("response" to response - field))
  }

  protected fun withAuthenticationProperties(
    change: AuthenticationProperties.() -> Unit,
    fn: () -> Unit,
  ) {
    val properties = tolgeeProperties.authentication
    val enabled = properties.enabled
    val nativeEnabled = properties.nativeEnabled
    properties.change()
    try {
      fn()
    } finally {
      properties.enabled = enabled
      properties.nativeEnabled = nativeEnabled
    }
  }

  protected fun withFrontEndUrl(
    frontEndUrl: String?,
    fn: () -> Unit,
  ) {
    val original = tolgeeProperties.frontEndUrl
    tolgeeProperties.frontEndUrl = frontEndUrl
    try {
      fn()
    } finally {
      tolgeeProperties.frontEndUrl = original
    }
  }

  protected fun randomBase64Url(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })

  protected fun withoutUserVerification(optionsJson: String): String =
    optionsJson.replace("\"userVerification\":\"required\"", "\"userVerification\":\"discouraged\"")

  companion object {
    val PASSWORD = PasskeysTestData.PASSWORD
    const val REGISTRATION_OPTIONS_URL = "/v2/user/passkeys/registration-options"
  }
}
