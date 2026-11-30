package io.tolgee.api.v2.controllers.passkey

import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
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
    val earlier = jwtService.emitToken(userId, isSuper = true)
    clearForcedDate()
    AuthorizedRequestFactory.init(current)
    return earlier
  }

  protected fun useNonSuperToken() {
    AuthorizedRequestFactory.init(jwtService.emitToken(userAccount!!.id, isSuper = false))
  }

  protected fun persistedUser(userId: Long = user.id): UserAccount = userAccountService.get(userId)

  protected fun passkeyCount(user: UserAccount) = passkeyRepository.countByUserAccountId(user.id)

  protected fun registrationOptions(): JsonNode =
    mapper.readTree(performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andGetContentAsString)

  protected fun authenticationOptions(): JsonNode =
    mapper.readTree(performAuthPost("/v2/user/passkeys/authentication-options", null).andIsOk.andGetContentAsString)

  protected fun loginOptions(): JsonNode =
    mapper.readTree(performPost("/api/public/passkey/authentication-options", null).andIsOk.andGetContentAsString)

  protected fun assertion(authenticator: PasskeyTestAuthenticator): Map<String, Any?> =
    assertionFor(authenticator, authenticationOptions())

  protected fun loginAssertion(authenticator: PasskeyTestAuthenticator): Map<String, Any?> =
    assertionFor(authenticator, loginOptions())

  protected fun assertionFor(
    authenticator: PasskeyTestAuthenticator,
    options: JsonNode,
    optionsJson: String = options["options"].toString(),
  ): Map<String, Any?> =
    mapOf(
      "challengeId" to options["challengeId"].asString(),
      "credential" to authenticator.get(optionsJson),
    )

  protected fun registrationBody(
    authenticator: PasskeyTestAuthenticator,
    name: String? = null,
  ): Map<String, Any?> {
    val options = registrationOptions()
    val credential = authenticator.create(options["options"].toString())
    return mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential, "name" to name)
  }

  protected fun register(
    authenticator: PasskeyTestAuthenticator,
    name: String? = null,
  ): JsonNode {
    val response = performAuthPost("/v2/user/passkeys", registrationBody(authenticator, name)).andIsOk
    return mapper.readTree(response.andGetContentAsString)
  }

  protected fun loginAs(account: UserAccount) {
    userAccount = account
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

  protected fun randomBase64Url(): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })

  protected fun withoutUserVerification(optionsJson: String): String =
    optionsJson.replace("\"userVerification\":\"required\"", "\"userVerification\":\"discouraged\"")

  companion object {
    val PASSWORD = PasskeysTestData.PASSWORD
  }
}
