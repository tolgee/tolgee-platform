package io.tolgee.api.v2.controllers.passkey

import io.tolgee.development.testDataBuilder.data.PasskeysTestData
import io.tolgee.fixtures.AuthorizedRequestFactory
import io.tolgee.fixtures.andGetContentAsString
import io.tolgee.fixtures.andIsOk
import io.tolgee.model.UserAccount
import io.tolgee.repository.passkey.UserPasskeyRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.NotificationTestUtil
import org.apache.commons.codec.binary.Base32
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import tools.jackson.databind.JsonNode
import java.util.Date

abstract class AbstractPasskeyTest : AuthorizedControllerTest() {
  @Autowired
  protected lateinit var notificationUtil: NotificationTestUtil

  @Autowired
  protected lateinit var passkeyRepository: UserPasskeyRepository

  protected val totpKey: ByteArray = Base32().decode(TOTP_KEY_BASE32)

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

  protected fun loginBody(username: String = user.username): Map<String, Any?> =
    mapOf("username" to username, "password" to PasskeysTestData.PASSWORD)

  protected fun enableTotpAndUseNewToken() {
    userAccountService.enableMfaTotp(userAccountService.get(user.id), totpKey, mfaService.generateStringCode(totpKey))
    refreshJwtToken()
  }

  /**
   * Revocation compares whole seconds, so a token from the same second as the revocation would still be accepted.
   */
  protected fun tokenIssuedEarlier(): String {
    val current = AuthorizedRequestFactory.token
    setForcedDate(Date(System.currentTimeMillis() - 10_000))
    val earlier = jwtService.emitToken(user.id, isSuper = true)
    clearForcedDate()
    AuthorizedRequestFactory.init(current)
    return earlier
  }

  protected fun <T> tenSecondsLater(block: () -> T): T {
    setForcedDate(Date(System.currentTimeMillis() + 10_000))
    try {
      return block()
    } finally {
      clearForcedDate()
    }
  }

  protected fun useNonSuperToken() {
    AuthorizedRequestFactory.init(jwtService.emitToken(user.id, isSuper = false))
  }

  protected fun persistedUser(): UserAccount = userAccountService.get(user.id)

  protected fun passkeyCount(user: UserAccount) = passkeyRepository.countByUserAccountId(user.id)

  protected fun registrationOptions(): JsonNode =
    mapper.readTree(performAuthPost("/v2/user/passkeys/registration-options", null).andIsOk.andGetContentAsString)

  protected fun authenticationOptions(): JsonNode =
    mapper.readTree(performAuthPost("/v2/user/passkeys/authentication-options", null).andIsOk.andGetContentAsString)

  protected fun loginAuthenticationOptions(username: String = user.username): JsonNode =
    mapper.readTree(
      performPost("/api/public/mfa/passkey/authentication-options", loginBody(username)).andIsOk.andGetContentAsString,
    )

  protected fun assertion(authenticator: PasskeyTestAuthenticator): Map<String, Any?> =
    assertionFor(authenticator, authenticationOptions())

  protected fun assertionFor(
    authenticator: PasskeyTestAuthenticator,
    options: JsonNode,
  ): Map<String, Any?> =
    mapOf(
      "challengeId" to options["challengeId"].asString(),
      "credential" to authenticator.get(options["options"].toString()),
    )

  protected fun registrationBody(
    authenticator: PasskeyTestAuthenticator,
    name: String? = null,
  ): Map<String, Any?> {
    val options = registrationOptions()
    val credential = authenticator.create(options["options"].toString())
    return mapOf("challengeId" to options["challengeId"].asString(), "credential" to credential, "name" to name)
  }

  protected fun registerAndUseNewToken(
    authenticator: PasskeyTestAuthenticator,
    name: String? = null,
  ): JsonNode {
    val response = performAuthPost("/v2/user/passkeys", registrationBody(authenticator, name)).andIsOk
    val result = mapper.readTree(response.andGetContentAsString)
    AuthorizedRequestFactory.init(result["accessToken"].asString())
    return result
  }

  companion object {
    const val TOTP_KEY_BASE32 = "meowmeowmeowmeow"
  }
}
