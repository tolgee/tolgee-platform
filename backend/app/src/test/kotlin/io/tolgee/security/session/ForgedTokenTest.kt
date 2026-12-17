package io.tolgee.security.session

import io.jsonwebtoken.Jwts
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.AllTokensInvalidatedTrigger
import io.tolgee.model.enums.UserSessionType
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_ACTING_USER_ID_CLAIM
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_AUDIENCE
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_DEVICE_ID_CLAIM
import io.tolgee.security.authentication.JwtService.Companion.SUPER_JWT_TOKEN_EXPIRATION_CLAIM
import io.tolgee.security.authentication.UserSessionHotCache
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import java.time.Duration
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@SpringBootTest
@AutoConfigureMockMvc
class ForgedTokenTest : AuthorizedControllerTest() {
  @Autowired
  @Qualifier("jwt_signing_key")
  lateinit var signingKey: SecretKey

  @Autowired
  lateinit var hotCache: UserSessionHotCache

  lateinit var testData: BaseTestData
  lateinit var attacker: UserAccount
  lateinit var admin: UserAccount

  @BeforeEach
  fun setup() {
    testData = BaseTestData()
    attacker = testData.root.addUserAccount { username = "forger@tolgee.io" }.self
    admin =
      testData.root
        .addUserAccount {
          username = "forged-admin@tolgee.io"
          role = UserAccount.Role.ADMIN
        }.self
    testDataService.saveTestData(testData.root)
    hotCache.invalidateAll()
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `a token whose device has no session is rejected`() {
    performWithToken(forge(subject = testData.user.id, deviceId = UUID.randomUUID().toString())).andIsUnauthorized
  }

  @Test
  fun `a token without a device is rejected`() {
    performWithToken(forge(subject = testData.user.id, deviceId = null)).andIsUnauthorized
  }

  @Test
  fun `the device of the forger's own session does not open another account, cached or not`() {
    val ownToken = jwtService.emitToken(attacker.id, type = UserSessionType.LOGIN_NATIVE)
    val ownDevice = jwtService.validateToken(ownToken).deviceId!!
    val forged = forge(subject = testData.user.id, deviceId = ownDevice)

    performWithToken(forged).andIsUnauthorized
    performWithToken(ownToken).andIsOk
    performWithToken(forged).andIsUnauthorized
  }

  @Test
  fun `an impersonation claim added to a real session is rejected`() {
    val token = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE)
    val device = jwtService.validateToken(token).deviceId!!
    performWithToken(token).andIsOk

    val forged = forge(subject = testData.user.id, deviceId = device, actingUserId = admin.id)

    performWithToken(forged).andIsUnauthorized
  }

  @Test
  fun `a forged expiry does not outlive the session`() {
    setForcedDate()
    val token = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE)
    val device = jwtService.validateToken(token).deviceId!!

    moveCurrentDate(Duration.ofMillis(tolgeeProperties.authentication.jwtExpiration + 1000))

    performWithToken(forge(subject = testData.user.id, deviceId = device)).andIsUnauthorized
  }

  @Test
  fun `a forged super claim gives no super powers the session was never granted`() {
    val token = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE)
    val device = jwtService.validateToken(token).deviceId!!

    jwtService
      .validateToken(forge(subject = testData.user.id, deviceId = device, superToken = true))
      .isSuperToken.assert
      .isFalse()

    val superToken = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE, isSuper = true)
    jwtService
      .validateToken(superToken)
      .isSuperToken.assert
      .isTrue()
  }

  @Test
  fun `invalidating all tokens kills the sessions, so a fresh forged issue time does not help`() {
    setForcedDate()
    val token = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE)
    val device = jwtService.validateToken(token).deviceId!!

    executeInNewTransaction {
      userAccountService.invalidateTokens(
        userAccountService.get(testData.user.id),
        AllTokensInvalidatedTrigger.PASSWORD_RESET,
      )
    }
    moveCurrentDate(Duration.ofSeconds(5))

    performWithToken(forge(subject = testData.user.id, deviceId = device)).andIsUnauthorized
  }

  private fun forge(
    subject: Long,
    deviceId: String?,
    actingUserId: Long? = null,
    superToken: Boolean = false,
  ): String {
    val now = currentDateProvider.date
    val builder =
      Jwts
        .builder()
        .signWith(signingKey)
        .issuedAt(now)
        .audience()
        .add(JWT_TOKEN_AUDIENCE)
        .and()
        .subject(subject.toString())
        .expiration(Date(now.time + 60_000))
    deviceId?.let { builder.claim(JWT_TOKEN_DEVICE_ID_CLAIM, it) }
    actingUserId?.let { builder.claim(JWT_TOKEN_ACTING_USER_ID_CLAIM, it.toString()) }
    if (superToken) {
      builder.claim(SUPER_JWT_TOKEN_EXPIRATION_CLAIM, Date(now.time + 60_000))
    }
    return builder.compact()
  }

  private fun performWithToken(token: String) =
    performGet("/v2/user", HttpHeaders().apply { add("Authorization", "Bearer $token") })
}
