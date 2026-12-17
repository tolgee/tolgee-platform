package io.tolgee.security.session

import io.tolgee.development.testDataBuilder.data.UserSessionStatesTestData
import io.tolgee.dtos.request.UserUpdatePasswordRequestDto
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.bearerHeaders
import io.tolgee.model.UserSession
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.repository.AuthAuditEventRepository
import io.tolgee.repository.UserSessionRepository
import io.tolgee.security.authentication.UserSessionHotCache
import io.tolgee.service.security.UserSessionService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.time.Duration
import java.util.Date

@SpringBootTest
@AutoConfigureMockMvc
class SessionRevocationTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var userSessionRepository: UserSessionRepository

  @Autowired
  lateinit var authAuditEventRepository: AuthAuditEventRepository

  @Autowired
  lateinit var userSessionService: UserSessionService

  @Autowired
  lateinit var hotCache: UserSessionHotCache

  lateinit var testData: UserSessionStatesTestData

  @BeforeEach
  fun setup() {
    testData = UserSessionStatesTestData()
    testDataService.saveTestData(testData.root)
    // frozen clock: an entry may then only disappear through an explicit eviction
    setForcedDate(Date())
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `revoking blocks the token and records one event`() {
    val token = emitToken()
    warmUp(token)

    val session = sessionOf(token)
    userSessionService.revoke(session, testData.user.id)

    performWithToken(token).andIsUnauthorized

    userSessionRepository
      .findByDeviceId(session.deviceId)!!
      .revokedById.assert
      .isEqualTo(testData.user.id)
    revokedEventsFor(session.deviceId).assert.hasSize(1)
  }

  @Test
  fun `eviction happens only after the revocation commits`() {
    val token = emitToken()
    warmUp(token)
    val deviceId = sessionOf(token).deviceId

    executeInNewTransaction {
      userSessionService.revoke(userSessionRepository.findByDeviceId(deviceId)!!, testData.user.id)
      cached(deviceId).assert.isNotNull
      cached(deviceId)!!
        .revoked.assert
        .isFalse()
    }

    cached(deviceId).assert.isNull()
  }

  @Test
  fun `revoking others keeps the current session and skips impersonation and foreign rows`() {
    val currentToken = emitToken()
    warmUp(currentToken)
    val otherTokens = (1..3).map { emitToken() }
    otherTokens.forEach { warmUp(it) }
    val otherDeviceIds = otherTokens.map { sessionOf(it).deviceId }

    val impersonation = testData.impersonationSession
    val foreign = testData.otherUserSession
    val alreadyRevoked = testData.revokedSession
    val originalRevokedAt = alreadyRevoked.revokedAt!!.time

    userSessionService.revokeAllOthers(
      userAccountId = testData.user.id,
      currentDeviceId = sessionOf(currentToken).deviceId,
      revokedById = testData.user.id,
    )

    performWithToken(currentToken).andIsOk
    otherTokens.forEach { performWithToken(it).andIsUnauthorized }

    userSessionRepository
      .findByDeviceId(impersonation.deviceId)!!
      .revokedAt.assert
      .isNull()
    userSessionRepository
      .findByDeviceId(foreign.deviceId)!!
      .revokedAt.assert
      .isNull()
    userSessionRepository
      .findByDeviceId(alreadyRevoked.deviceId)!!
      .revokedAt!!
      .time
      .assert
      .isEqualTo(originalRevokedAt)

    otherDeviceIds.forEach { revokedEventsFor(it).assert.hasSize(1) }
    revokedEventsFor(impersonation.deviceId).assert.isEmpty()
    revokedEventsFor(foreign.deviceId).assert.isEmpty()
  }

  @Test
  fun `revoking others ends the live sessions from before the watermark and skips expired ones`() {
    val currentToken = emitToken()
    val expired = testData.expiredSession
    val dead = testData.staleSession

    userSessionService.revokeAllOthers(
      userAccountId = testData.user.id,
      currentDeviceId = sessionOf(currentToken).deviceId,
      revokedById = testData.user.id,
    )

    userSessionRepository
      .findByDeviceId(expired.deviceId)!!
      .revokedAt.assert
      .isNull()
    userSessionRepository
      .findByDeviceId(dead.deviceId)!!
      .revokedAt.assert.isNotNull
  }

  @Test
  fun `last used writer never resurrects a revoked session`() {
    val session = testData.revokedSession
    val originalLastUsed = session.lastUsedAt!!.time

    userSessionService.updateLastUsedAsync(session.deviceId, Date(currentDateProvider.date.time + 100000))
    Thread.sleep(1000)

    val reloaded = userSessionRepository.findByDeviceId(session.deviceId)!!
    reloaded.revokedAt.assert.isNotNull
    reloaded.lastUsedAt!!
      .time.assert
      .isEqualTo(originalLastUsed)
  }

  @Test
  fun `session with a mismatched subject is rejected`() {
    val token = emitToken()
    val session = sessionOf(token)

    executeInNewTransaction {
      val row = userSessionRepository.findByDeviceId(session.deviceId)!!
      row.userAccountId = testData.otherUser.id
      userSessionRepository.save(row)
    }
    hotCache.invalidateAll()

    performWithToken(token).andIsUnauthorized
  }

  @Test
  fun `cache entry expires by write time, not by access time`() {
    val token = emitToken()
    warmUp(token)
    val session = sessionOf(token)

    executeInNewTransaction {
      val row = userSessionRepository.findByDeviceId(session.deviceId)!!
      row.revokedAt = currentDateProvider.date
      userSessionRepository.save(row)
    }

    val ttl = tolgeeProperties.authentication.sessionAudit.sessionCacheTtlMs
    moveCurrentDate(Duration.ofMillis(ttl / 2))
    performWithToken(token).andIsOk

    moveCurrentDate(Duration.ofMillis(ttl / 2 + 1000))
    performWithToken(token).andIsUnauthorized
  }

  @Test
  fun `authenticated requests do not read the session table once cached`() {
    val token = emitToken()
    warmUp(token)
    val deviceId = sessionOf(token).deviceId

    val before = cached(deviceId)
    before.assert.isNotNull

    repeat(3) { performWithToken(token).andIsOk }

    // still the very same entry: no cold miss happened in between
    cached(deviceId).assert.isSameAs(before)
  }

  @Test
  fun `a password change keeps the caller signed in and ends every other session of the user`() {
    val callerToken = emitToken()
    val otherToken = emitToken()
    warmUp(otherToken)

    val newToken = changePassword(callerToken)

    performWithToken(newToken).andIsOk
    performWithToken(otherToken).andIsUnauthorized
    userSessionRepository
      .findByDeviceId(testData.impersonationSession.deviceId)!!
      .revokedAt.assert.isNotNull
  }

  @Test
  fun `a password change ends the impersonations the user started`() {
    val supporterToken = jwtService.emitToken(testData.supporter.id, type = UserSessionType.LOGIN_NATIVE)
    val impersonationToken = impersonateAsSupporter()
    warmUp(impersonationToken)

    changePassword(supporterToken)

    performWithToken(impersonationToken).andIsUnauthorized
  }

  @Test
  fun `signing out other sessions ends the impersonations the user started`() {
    val supporterToken = jwtService.emitToken(testData.supporter.id, type = UserSessionType.LOGIN_NATIVE)
    val impersonationToken = impersonateAsSupporter()
    warmUp(impersonationToken)

    userSessionService.revokeAllOthers(
      userAccountId = testData.supporter.id,
      currentDeviceId = sessionOf(supporterToken).deviceId,
      revokedById = testData.supporter.id,
    )

    performWithToken(impersonationToken).andIsUnauthorized
    performWithToken(supporterToken).andIsOk
  }

  @Test
  fun `a read-only impersonation can sign itself out`() {
    val token = impersonateAsSupporter()

    performDelete("/v2/user/sessions/current", null, bearerHeaders(token)).andIsOk

    performWithToken(token).andIsUnauthorized
  }

  private fun impersonateAsSupporter(): String =
    jwtService.emitToken(
      testData.user.id,
      type = UserSessionType.IMPERSONATION,
      actingAsUserAccountId = testData.supporter.id,
      isReadOnly = true,
    )

  private fun changePassword(token: String): String {
    val body =
      performPut(
        "/v2/user/password",
        UserUpdatePasswordRequestDto(currentPassword = "admin", password = "new password 123"),
        bearerHeaders(token),
      ).andIsOk
        .andReturn()
        .response.contentAsString
    return jacksonObjectMapper().readTree(body)["accessToken"].asText()
  }

  private fun cached(deviceId: String) = hotCache.get(deviceId) { null }

  private fun emitToken(): String = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE)

  private fun sessionOf(token: String): UserSession {
    val deviceId = jwtService.validateToken(token).deviceId!!
    return userSessionRepository.findByDeviceId(deviceId)!!
  }

  private fun warmUp(token: String) {
    performWithToken(token).andIsOk
  }

  private fun performWithToken(token: String) =
    performGet("/v2/user", HttpHeaders().apply { add("Authorization", "Bearer $token") })

  private fun revokedEventsFor(deviceId: String) =
    authAuditEventRepository.findAll().filter {
      it.type == AuthAuditEventType.SESSION_REVOKED && it.deviceId == deviceId
    }
}
