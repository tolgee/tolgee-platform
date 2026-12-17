package io.tolgee.security.session

import io.tolgee.development.testDataBuilder.data.UserSessionLifecycleTestData
import io.tolgee.exceptions.AuthExpiredException
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.waitForNotThrowing
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.AuthAuditEventRepository
import io.tolgee.repository.UserSessionRepository
import io.tolgee.service.security.UserSessionService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.util.Date
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
class UserSessionLifecycleTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var userSessionRepository: UserSessionRepository

  @Autowired
  lateinit var authAuditEventRepository: AuthAuditEventRepository

  @Autowired
  lateinit var userSessionService: UserSessionService

  lateinit var testData: UserSessionLifecycleTestData

  @BeforeEach
  fun setup() {
    testData = UserSessionLifecycleTestData()
    testDataService.saveTestData(testData.root)
  }

  @AfterEach
  fun cleanup() {
    RequestContextHolder.resetRequestAttributes()
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `native login creates a session and a login event`() {
    val response = doAuthentication(testData.user.username, "admin")
    response.andIsOk

    val sessions = userSessionRepository.findAll().filter { it.userAccountId == testData.user.id }
    sessions.assert.hasSize(1)
    sessions
      .first()
      .type.assert
      .isEqualTo(UserSessionType.LOGIN_NATIVE)

    val events = eventsOf(testData.user.id, AuthAuditEventType.LOGIN)
    events.assert.hasSize(1)
    events
      .first()
      .data
      ?.get("sessionType")
      .assert
      .isEqualTo(UserSessionType.LOGIN_NATIVE.name)
  }

  @Test
  fun `records ip and user agent from the request`() {
    performLoginWithHeaders("10.11.12.13", "Mozilla/5.0 (X11; Linux x86_64) Firefox/119.0")

    val session = userSessionRepository.findAll().first { it.userAccountId == testData.user.id }
    session.ip.assert.isEqualTo("10.11.12.13")
    session.userAgent.assert.isEqualTo("Mozilla/5.0 (X11; Linux x86_64) Firefox/119.0")
  }

  @Test
  fun `truncates over-long ip and user agent instead of failing`() {
    performLoginWithHeaders("1".repeat(300), "u".repeat(600))

    val session = userSessionRepository.findAll().first { it.userAccountId == testData.user.id }
    session.ip!!
      .length.assert
      .isEqualTo(64)
    session.userAgent!!
      .length.assert
      .isEqualTo(255)
  }

  @Test
  fun `refresh updates the same session and keeps its type`() {
    val deviceId =
      withRequestContext {
        jwtService.validateToken(jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_GITHUB)).deviceId!!
      }

    val created = userSessionRepository.findByDeviceId(deviceId)!!
    val originalExpiry = created.expiresAt

    moveCurrentDate(java.time.Duration.ofMinutes(5))
    withRequestContext {
      jwtService.emitRefreshToken(testData.user.id, deviceId)
    }

    val sessions = userSessionRepository.findAll().filter { it.deviceId == deviceId }
    sessions.assert.hasSize(1)
    val refreshed = sessions.first()
    refreshed.type.assert.isEqualTo(UserSessionType.LOGIN_GITHUB)
    refreshed.lastRefreshedAt.assert.isNotNull
    refreshed.expiresAt.time.assert
      .isGreaterThan(originalExpiry.time)

    val refreshEvents = eventsOf(testData.user.id, AuthAuditEventType.TOKEN_REFRESH)
    refreshEvents.assert.hasSize(1)
    refreshEvents
      .first()
      .data
      ?.get("sessionType")
      .assert
      .isEqualTo(UserSessionType.LOGIN_GITHUB.name)
  }

  @Test
  fun `refreshing a device that has no session is rejected and creates none`() {
    val deviceId = UUID.randomUUID().toString()

    withRequestContext {
      assertThrows<AuthExpiredException> { jwtService.emitRefreshToken(testData.user.id, deviceId) }
    }

    userSessionRepository.findByDeviceId(deviceId).assert.isNull()
  }

  @Test
  fun `refresh of a revoked session is rejected and never rewrites it`() {
    val seeded = testData.revokedSession
    val deviceId = seeded.deviceId
    val owner = testData.otherUser

    withRequestContext(ip = "2.2.2.2", userAgent = "new-agent") {
      assertThrows<AuthExpiredException> { jwtService.emitRefreshToken(owner.id, deviceId) }
    }
    authAuditEventRepository
      .findAll()
      .filter { it.type == AuthAuditEventType.TOKEN_REFRESH && it.deviceId == deviceId }
      .assert
      .isEmpty()

    val row = userSessionRepository.findByDeviceId(deviceId)!!
    row.type.assert.isEqualTo(UserSessionType.LOGIN_GITHUB)
    row.revokedAt.assert.isNotNull
    row.revokedById.assert.isEqualTo(owner.id)
    row.lastRefreshedAt.assert.isNull()
    row.ip.assert.isNotEqualTo("2.2.2.2")
    row.expiresAt.time.assert
      .isEqualTo(seeded.expiresAt.time)
  }

  @Test
  fun `rolled back token emission leaves no session and no event`() {
    val userId = testData.user.id

    val thrown =
      runCatching {
        executeInNewTransaction {
          jwtService.emitToken(userId, type = UserSessionType.LOGIN_NATIVE)
          throw TestRollbackException()
        }
      }
    thrown.isFailure.assert.isTrue()

    userSessionRepository
      .findAll()
      .filter { it.userAccountId == userId }
      .assert
      .isEmpty()
    authAuditEventRepository
      .findAll()
      .filter { it.userAccountId == userId }
      .assert
      .isEmpty()
  }

  @Test
  fun `deleting the user drops their sessions while audit events survive`() {
    val user = testData.otherUser
    withRequestContext {
      jwtService.emitToken(user.id, type = UserSessionType.LOGIN_NATIVE)
    }
    eventsOf(user.id, AuthAuditEventType.LOGIN).assert.hasSize(1)

    executeInNewTransaction {
      userAccountService.delete(userAccountService.get(user.id))
    }

    userSessionRepository
      .findAll()
      .filter { it.userAccountId == user.id }
      .assert
      .isEmpty()
    eventsOf(user.id, AuthAuditEventType.LOGIN).assert.hasSize(1)
  }

  @Test
  fun `last used write is debounced and touches nothing else`() {
    setForcedDate(Date())
    val token = loginAndGetToken()
    val deviceId = deviceIdOf(token)

    // a session this fresh counts as just used, so nothing is written yet
    performWithToken(token)
    Thread.sleep(500)
    userSessionRepository
      .findByDeviceId(deviceId)!!
      .lastUsedAt.assert
      .isNull()

    val before = userSessionRepository.findByDeviceId(deviceId)!!

    // still inside the debounce interval
    moveCurrentDate(java.time.Duration.ofSeconds(30))
    performWithToken(token)
    Thread.sleep(500)
    userSessionRepository
      .findByDeviceId(deviceId)!!
      .lastUsedAt.assert
      .isNull()

    moveCurrentDate(java.time.Duration.ofMinutes(6))
    performWithToken(token)
    waitForNotThrowing(throwableClass = AssertionError::class, timeout = 5000) {
      executeInNewTransaction {
        userSessionRepository
          .findByDeviceId(deviceId)!!
          .lastUsedAt.assert.isNotNull
      }
    }

    val after = userSessionRepository.findByDeviceId(deviceId)!!
    after.ip.assert.isEqualTo(before.ip)
    after.userAgent.assert.isEqualTo(before.userAgent)
    after.type.assert.isEqualTo(before.type)
    after.revokedAt.assert.isNull()
  }

  private fun eventsOf(
    userAccountId: Long,
    type: AuthAuditEventType,
  ) = authAuditEventRepository.findAll().filter { it.userAccountId == userAccountId && it.type == type }

  private fun loginAndGetToken(): String {
    val result = doAuthentication(testData.user.username, "admin")
    val body = result.andReturn().response.contentAsString
    return mapper.readTree(body)["accessToken"].asText()
  }

  private fun deviceIdOf(token: String): String {
    val auth = jwtService.validateToken(token)
    return auth.deviceId!!
  }

  private fun performWithToken(token: String) {
    performGet(
      "/v2/user",
      org.springframework.http
        .HttpHeaders()
        .apply { add("Authorization", "Bearer $token") },
    ).andIsOk
  }

  private fun performLoginWithHeaders(
    ip: String,
    userAgent: String,
  ) {
    perform(
      org.springframework.test.web.servlet.request.MockMvcRequestBuilders
        .post("/api/public/generatetoken")
        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
        .header("User-Agent", userAgent)
        .with {
          it.remoteAddr = ip
          it
        }.content(
          mapper.writeValueAsString(
            mapOf("username" to testData.user.username, "password" to "admin"),
          ),
        ),
    ).andIsOk
  }

  private fun <T> withRequestContext(
    ip: String? = null,
    userAgent: String? = null,
    fn: () -> T,
  ): T {
    val request = MockHttpServletRequest()
    ip?.let { request.remoteAddr = it }
    userAgent?.let { request.addHeader("User-Agent", it) }
    RequestContextHolder.setRequestAttributes(ServletRequestAttributes(request))
    try {
      return fn()
    } finally {
      RequestContextHolder.resetRequestAttributes()
    }
  }

  private class TestRollbackException : RuntimeException("rollback")
}
