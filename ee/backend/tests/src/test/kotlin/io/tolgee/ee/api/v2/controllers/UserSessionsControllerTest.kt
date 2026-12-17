package io.tolgee.ee.api.v2.controllers

import io.tolgee.development.testDataBuilder.data.UserSessionStatesTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.andIsUnauthorized
import io.tolgee.fixtures.node
import io.tolgee.model.enums.AuthAuditEventType
import io.tolgee.model.enums.UserSessionType
import io.tolgee.model.oauth2.OAuth2Grant
import io.tolgee.repository.AuthAuditEventRepository
import io.tolgee.repository.UserSessionRepository
import io.tolgee.repository.oauth2.OAuth2GrantRepository
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import java.util.Date

@SpringBootTest
@AutoConfigureMockMvc
class UserSessionsControllerTest : AuthorizedControllerTest() {
  @Autowired
  lateinit var userSessionRepository: UserSessionRepository

  @Autowired
  lateinit var authAuditEventRepository: AuthAuditEventRepository

  @Autowired
  lateinit var grantRepository: OAuth2GrantRepository

  lateinit var testData: UserSessionStatesTestData
  lateinit var grant: OAuth2Grant
  lateinit var foreignGrant: OAuth2Grant

  @BeforeEach
  fun setup() {
    testData = UserSessionStatesTestData()
    grant = testData.addConnectedGrant()
    foreignGrant = testData.addConnectedGrant(testData.otherUserAccountBuilder)
    testDataService.saveTestData(testData.root)
    userAccount = testData.user
    setForcedDate(Date())
  }

  @AfterEach
  fun cleanup() {
    clearForcedDate()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `lists only the callers own live sessions`() {
    val ids = listedIds()
    ids.assert.contains(testData.liveSession.id)
    ids.assert.doesNotContain(
      testData.revokedSession.id,
      testData.expiredSession.id,
      testData.impersonationSession.id,
      testData.otherUserSession.id,
    )
  }

  @Test
  fun `marks the session of the calling token as current`() {
    performAuthGet("/v2/user/sessions").andIsOk.andAssertThatJson {
      node("_embedded.sessions") {
        node("[0].isCurrent").isEqualTo(true)
      }
    }
  }

  @Test
  fun `exposes the expiry of a session`() {
    val session = testData.liveSession

    performAuthGet("/v2/user/sessions").andIsOk.andAssertThatJson {
      node("_embedded.sessions").isArray.anySatisfy {
        it.toString().contains(session.expiresAt.time.toString())
      }
    }
  }

  @Test
  fun `revokes a session and stays idempotent`() {
    val session = testData.liveSession

    performAuthDelete("/v2/user/sessions/${session.id}").andIsOk
    val revokedAt = userSessionRepository.findById(session.id).get().revokedAt
    revokedAt.assert.isNotNull

    performAuthDelete("/v2/user/sessions/${session.id}").andIsOk
    userSessionRepository
      .findById(session.id)
      .get()
      .revokedAt!!
      .time.assert
      .isEqualTo(revokedAt!!.time)
    revokedEventsFor(session.deviceId).assert.hasSize(1)
  }

  @Test
  fun `reports impersonation sessions and unknown ids as missing`() {
    val impersonation = testData.impersonationSession

    performAuthDelete("/v2/user/sessions/${impersonation.id}").andIsNotFound
    performAuthDelete("/v2/user/sessions/${impersonation.id + 999999}").andIsNotFound
  }

  @Test
  fun `hides a session of another user rather than forbidding it`() {
    val foreign = testData.otherUserSession

    // 404, not 403: a distinct status would tell a caller which session ids exist on other accounts
    performAuthDelete("/v2/user/sessions/${foreign.id}").andIsNotFound
  }

  @Test
  fun `revoking others keeps the current session and leaves other users alone`() {
    val mine = testData.liveSession
    val foreign = testData.otherUserSession

    performAuthDelete("/v2/user/sessions/other").andIsOk

    userSessionRepository
      .findById(mine.id)
      .get()
      .revokedAt.assert.isNotNull
    userSessionRepository
      .findById(foreign.id)
      .get()
      .revokedAt.assert
      .isNull()
    revokedEventsFor(foreign.deviceId).assert.isEmpty()
    // the caller can still use its own token
    performAuthGet("/v2/user/sessions").andIsOk
  }

  @Test
  fun `revoking other sessions also disconnects the callers apps`() {
    performAuthDelete("/v2/user/sessions/other").andIsOk

    grantRepository.existsById(grant.id).assert.isFalse()
    grantRepository.existsById(foreignGrant.id).assert.isTrue()
    authAuditEventRepository
      .findAll()
      .filter { it.type == AuthAuditEventType.OAUTH_GRANT_REVOKED && it.targetId == grant.id }
      .assert
      .hasSize(1)
  }

  @Test
  fun `revoking the current session ends it`() {
    performAuthGet("/v2/user/sessions").andIsOk
    performAuthDelete("/v2/user/sessions/current").andIsOk

    performAuthGet("/v2/user/sessions").andIsUnauthorized
  }

  @Test
  fun `listing and revoking both work without a super token`() {
    val token = jwtService.emitToken(testData.user.id, type = UserSessionType.LOGIN_NATIVE, isSuper = false)
    val session = testData.liveSession

    performWithToken(org.springframework.http.HttpMethod.GET, "/v2/user/sessions", token).andIsOk

    // ordered so that revoking the caller's own session comes last
    performWithToken(
      org.springframework.http.HttpMethod.DELETE,
      "/v2/user/sessions/${session.id}",
      token,
    ).andIsOk
    performWithToken(org.springframework.http.HttpMethod.DELETE, "/v2/user/sessions/other", token).andIsOk
    performWithToken(org.springframework.http.HttpMethod.DELETE, "/v2/user/sessions/current", token).andIsOk
  }

  @Test
  fun `sessions dropped by a password change disappear from the listing`() {
    val stale = testData.staleSession
    listedIds().assert.contains(stale.id)

    executeInNewTransaction {
      userAccountService.invalidateTokens(
        userAccountService.get(testData.user.id),
        io.tolgee.model.enums.AllTokensInvalidatedTrigger.PASSWORD_CHANGE,
      )
    }
    loginAsUser(testData.user.username)

    listedIds().assert.doesNotContain(stale.id)
    authAuditEventRepository
      .findAll()
      .filter { it.type == AuthAuditEventType.ALL_TOKENS_INVALIDATED && it.userAccountId == testData.user.id }
      .assert
      .isNotEmpty
  }

  private fun listedIds(): List<Long> {
    val body =
      performAuthGet("/v2/user/sessions?size=100")
        .andIsOk
        .andReturn()
        .response.contentAsString
    val embedded = mapper.readTree(body)["_embedded"] ?: return emptyList()
    val sessions = embedded["sessions"] ?: return emptyList()
    return sessions.values().map { it["id"].asLong() }
  }

  private fun revokedEventsFor(deviceId: String) =
    authAuditEventRepository.findAll().filter {
      it.type == AuthAuditEventType.SESSION_REVOKED && it.deviceId == deviceId
    }

  private fun performWithToken(
    method: org.springframework.http.HttpMethod,
    url: String,
    token: String,
  ) = perform(
    org.springframework.test.web.servlet.request.MockMvcRequestBuilders
      .request(method, url)
      .header(HttpHeaders.AUTHORIZATION, "Bearer $token"),
  )
}
