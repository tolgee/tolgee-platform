package io.tolgee.security.session

import io.jsonwebtoken.Jwts
import io.tolgee.development.testDataBuilder.data.BaseTestData
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserSessionType
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_ACTING_USER_ID_CLAIM
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_AUDIENCE
import io.tolgee.security.authentication.JwtService.Companion.JWT_TOKEN_DEVICE_ID_CLAIM
import io.tolgee.security.authentication.UserSessionHotCache
import io.tolgee.testing.AuthorizedControllerTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

/**
 * Someone holding the signing secret can mint a validly signed token for any user. Only a session row created by a
 * real sign-in may make such a token work.
 */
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

  private fun forge(
    subject: Long,
    deviceId: String?,
    actingUserId: Long? = null,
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
    return builder.compact()
  }

  private fun performWithToken(token: String) =
    performGet("/v2/user", HttpHeaders().apply { add("Authorization", "Bearer $token") })
}
