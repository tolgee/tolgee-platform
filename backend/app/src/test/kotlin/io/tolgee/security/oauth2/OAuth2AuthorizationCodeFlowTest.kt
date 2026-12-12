package io.tolgee.security.oauth2

import io.tolgee.constants.Message
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.model.enums.Scope
import io.tolgee.model.oauth2.OAuth2Grant
import io.tolgee.repository.oauth2.OAuth2SupersededRefreshTokenRepository
import io.tolgee.testing.assert
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Date

/**
 * The consent-screen API and the project binding it produces: what the screen may offer, what a decision stores on the
 * grant, and what a reconnect sees. Protocol edge cases live in the `*ConformanceTest` classes; what an issued token
 * then reaches lives in [OAuth2AccessTokenFlowTest].
 */
class OAuth2AuthorizationCodeFlowTest : AbstractOAuth2FlowTest() {
  @Autowired
  private lateinit var supersededRepository: OAuth2SupersededRefreshTokenRepository

  @Test
  fun `refresh grant is rejected after the user invalidates their tokens`() {
    val refreshToken = completeFlow(projectId = testData.project.id).get("refresh_token").asString()

    val user = userAccountService.get(testData.user.id)
    user.tokensValidNotBefore = Date(System.currentTimeMillis() + 3_600_000)
    userAccountService.save(user)

    driver
      .refresh(refreshToken, CLIENT_ID)
      .andReturn()
      .response.status.assert
      .isEqualTo(400)
    grantsForUser().assert.isZero()
  }

  @Test
  fun `changing the password revokes the user's OAuth grants`() {
    completeFlow(projectId = testData.project.id)
    grantsForUser().assert.isNotZero()

    userAccountService.setUserPassword(userAccountService.get(testData.user.id), "new-password-123")

    grantsForUser().assert.isZero()
  }

  @Test
  fun `refresh grant is rejected and revoked after the subject user is deleted`() {
    val refreshToken = completeFlow(projectId = testData.project.id).get("refresh_token").asString()
    val userId = testData.user.id

    userAccountService.delete(userId)

    driver
      .refresh(refreshToken, CLIENT_ID)
      .andReturn()
      .response.status.assert
      .isEqualTo(400)
    grantsForUser(userId).assert.isZero()
  }

  @Test
  fun `a grant at its ceiling makes room from rows past the floor rather than stopping`() {
    // The second rotation is the first with a predecessor to demote; the first has none.
    val (grant, refreshToken) = rotatedOnce()
    val ceiling = OAuth2AuthorizationService.MAX_HISTORY_ROWS_PER_GRANT
    val ancient = Instant.now().minus(Duration.ofDays(400))
    val oldest = supersededRepository.saveAll(testData.supersededRefreshTokensFor(grant, ceiling, ancient)).last()

    json(driver.refresh(refreshToken, CLIENT_ID))

    supersededRepository.countByGrantId(grant.id).assert.isEqualTo(ceiling.toLong())
    supersededRepository.existsById(oldest.id).assert.isFalse()
  }

  @Test
  fun `a grant whose whole history is younger than the floor stops recording rather than evicting`() {
    val (grant, refreshToken) = rotatedOnce()
    val ceiling = OAuth2AuthorizationService.MAX_HISTORY_ROWS_PER_GRANT
    val young = supersededRepository.saveAll(testData.supersededRefreshTokensFor(grant, ceiling)).toList()

    val refreshed = json(driver.refresh(refreshToken, CLIENT_ID))

    refreshed
      .get("access_token")
      .asString()
      .assert
      .isNotBlank()
    young.forEach { supersededRepository.existsById(it.id).assert.isTrue() }
    supersededRepository.countByGrantId(grant.id).assert.isEqualTo(ceiling.toLong())
  }

  /** A grant that has rotated once, so the next rotation has a predecessor to demote into the history. */
  private fun rotatedOnce(): Pair<OAuth2Grant, String> {
    val first = completeFlow(projectId = testData.project.id)
    val second = json(driver.refresh(first.get("refresh_token").asString(), CLIENT_ID))
    return stored(second.get("access_token").asString()) to second.get("refresh_token").asString()
  }

  @Test
  fun `the token response names the project a single-project consent bound`() {
    val tokens = completeFlow(projectId = testData.project.id)

    tokens
      .get("project_id")
      .asLong()
      .assert
      .isEqualTo(testData.project.id)
  }

  @Test
  fun `the token response names no project when the consent covered all of them`() {
    val tokens = completeFlow(projectId = null)

    tokens.has("project_id").assert.isFalse()
  }

  @Test
  fun `a refresh keeps naming the project the consent bound`() {
    val refreshToken = completeFlow(projectId = testData.project.id).get("refresh_token").asString()

    val refreshed = json(driver.refresh(refreshToken, CLIENT_ID))

    refreshed
      .get("project_id")
      .asLong()
      .assert
      .isEqualTo(testData.project.id)
  }

  @Test
  fun `a scope deselected at consent is absent from the issued token`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = "translations.view translations.edit")
    val accessToken = tokenFrom(pending, approvedScopes = listOf("translations.view")).get("access_token").asString()

    stored(accessToken)
      .maxGrantedScopeValues.assert
      .contains("translations.view")
      .doesNotContain("translations.edit")
  }

  @Test
  fun `a grant stores Scope names, not the wire values it was requested with`() {
    val accessToken = accessToken(projectId = testData.project.id)
    val grant = stored(accessToken)

    grant.maxGrantedScopes.assert.isEqualTo(Scope.TRANSLATIONS_VIEW.name)
    grant.maxGrantedScopeValues.assert.containsExactly(Scope.TRANSLATIONS_VIEW.value)
  }

  @Test
  fun `the code-delivery redirect echoes the client's own state and the RFC 9207 iss`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val codeRedirect = driver.consentRedirect(pending, projectId = testData.project.id)

    val echoedState = URLDecoder.decode(driver.queryParam(codeRedirect, "state")!!, StandardCharsets.UTF_8)
    echoedState.assert.isEqualTo("client-state").isNotEqualTo(pending.state)
    // Read live rather than hardcoded: another test in the same JVM can change the URL property it derives from.
    assertThat(URLDecoder.decode(driver.queryParam(codeRedirect, "iss")!!, StandardCharsets.UTF_8))
      .isEqualTo(oauth2IssuerResolver.issuerUrl)
  }

  @Test
  fun `a reconnect after a completed consent shows the consent screen again`() {
    completeFlow(projectId = testData.project.id)

    val location =
      driver
        .authorize(
          CLIENT_ID,
          REDIRECT,
          mapOf(
            "response_type" to "code",
            "scope" to "translations.view",
            "code_challenge" to OAuth2FlowDriver.randomChallenge(),
            "code_challenge_method" to "S256",
          ),
        ).andReturn()
        .response
        .getHeader("Location")

    location.assert.isNotNull().contains(OAuth2Constants.CONSENT_PAGE_PATH)
    driver.queryParam(location!!, "code").assert.isNull()
  }

  @Test
  fun `a second consent can bind the token to a different project`() {
    completeFlow(projectId = testData.project.id)

    val second = accessToken(projectId = publicProjectId)

    stored(second).boundProjectIds().assert.containsExactly(publicProjectId)
  }

  @Test
  fun `a single project chosen on the consent screen binds the token to it`() {
    assertThat(stored(accessToken(projectId = testData.project.id)).boundProjectIds())
      .containsExactly(testData.project.id)
  }

  @Test
  fun `choosing all projects on the consent screen keeps the token unscoped`() {
    assertThat(stored(accessToken(projectId = null)).boundProjectIds()).isNull()
  }

  @Test
  fun `the client's authorize hint binds nothing on its own`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, hintProjectId = testData.project.id)
    val accessToken = tokenFrom(pending, projectId = null).get("access_token").asString()

    stored(accessToken).boundProjectIds().assert.isNull()
  }

  @Test
  fun `a consent-screen project choice overrides the client's authorize hint`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, hintProjectId = INACCESSIBLE_PROJECT_ID)
    val accessToken = tokenFrom(pending, projectId = testData.project.id).get("access_token").asString()

    stored(accessToken).boundProjectIds().assert.containsExactly(testData.project.id)
  }

  @Test
  fun `a consent-selected token keeps its project binding after a refresh`() {
    val first = completeFlow(projectId = testData.project.id)
    val refreshed = json(driver.refresh(first.get("refresh_token").asString(), CLIENT_ID))

    assertThat(stored(refreshed.get("access_token").asString()).boundProjectIds())
      .containsExactly(testData.project.id)
  }

  @Test
  fun `consent-info names no project when the client sent no hint`() {
    val jwt = jwt()

    val info = consentInfo(jwt, driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT).state)

    info
      .get("project")
      .isNull.assert
      .isTrue()
    info
      .get("requestedProjectId")
      .isNull.assert
      .isTrue()
  }

  @Test
  fun `consent-info reports the requested id but no project when the hint is one the user cannot reach`() {
    val jwt = jwt()

    listOf(otherProjectId, INACCESSIBLE_PROJECT_ID).forEach { hinted ->
      val pending = driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, hintProjectId = hinted)
      val info = consentInfo(jwt, pending.state)

      info
        .get("project")
        .isNull.assert
        .isTrue()
      info
        .get("requestedProjectId")
        .asLong()
        .assert
        .isEqualTo(hinted)
    }
  }

  @Test
  fun `consent-info resolves a hinted project the user can reach`() {
    val jwt = jwt()

    val pending = driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, hintProjectId = testData.project.id)
    val hinted = consentInfo(jwt, pending.state).get("project")

    hinted
      .get("id")
      .asLong()
      .assert
      .isEqualTo(testData.project.id)
    hinted
      .get("name")
      .asString()
      .assert
      .isEqualTo(testData.project.name)
    hinted
      .get("organizationId")
      .asLong()
      .assert
      .isEqualTo(testData.project.organizationOwner.id)
    hinted
      .get("organizationName")
      .asString()
      .assert
      .isEqualTo(testData.project.organizationOwner.name)
    hinted
      .get("organizationRole")
      .asString()
      .assert
      .isEqualTo("OWNER")
  }

  @Test
  fun `consent-info marks only the client's required scopes as required`() {
    val jwt = jwt()
    val pending =
      driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, scope = "translations.view translations.edit")
    val info = consentInfo(jwt, pending.state)

    info
      .get("scopes")
      .toString()
      .assert
      .contains("translations.view")
      .contains("translations.edit")
    info
      .get("requiredScopes")
      .toString()
      .assert
      .contains("translations.view")
      .doesNotContain("translations.edit")
  }

  @Test
  fun `consent-info lists a requested organization scope separately and never as required`() {
    val jwt = jwt()
    val pending =
      driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, scope = "keys.view organization-glossaries.manage")
    val info = consentInfo(jwt, pending.state)

    info
      .get("scopes")
      .toString()
      .assert
      .isEqualTo("""["keys.view","organization-glossaries.manage"]""")
    info
      .get("organizationScopes")
      .toString()
      .assert
      .isEqualTo("""["organization-glossaries.manage"]""")
    info
      .get("requiredScopes")
      .toString()
      .assert
      .doesNotContain("organization")
  }

  @Test
  fun `an organization scope left unchecked at consent is absent from the issued token`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = "keys.view organization-glossaries.manage")
    val accessToken = tokenFrom(pending, approvedScopes = listOf("keys.view")).get("access_token").asString()

    stored(accessToken).issuedTokenScopeSet().assert.containsExactly(Scope.KEYS_VIEW)
  }

  @Test
  fun `an organization scope approved at consent is stored on the grant`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = "keys.view organization-glossaries.manage")
    val approved = listOf("keys.view", "organization-glossaries.manage")
    val accessToken = tokenFrom(pending, approvedScopes = approved).get("access_token").asString()

    stored(accessToken)
      .issuedTokenScopeSet()
      .assert
      .containsExactlyInAnyOrder(Scope.KEYS_VIEW, Scope.ORGANIZATION_GLOSSARIES_MANAGE)
  }

  @Test
  fun `consent-info leaves out a scope the server does not know`() {
    val jwt = jwt()
    val pending =
      driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, scope = "translations.view not.a.tolgee.scope")

    consentInfo(jwt, pending.state)
      .get("scopes")
      .toString()
      .assert
      .contains("translations.view")
      .doesNotContain("not.a.tolgee.scope")
  }

  @Test
  fun `consent-info describes the pending authorization it is keyed by`() {
    val jwt = jwt()
    val pending = driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, scope = "translations.view")

    consentInfo(jwt, pending.state)
      .get("scopes")
      .toString()
      .assert
      .contains("translations.view")
      .doesNotContain("translations.edit")
  }

  @Test
  fun `consent-info for another user's pending authorization is not found`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    driver
      .consentInfo(jwtService.emitToken(testData.otherUser.id), pending.state)
      .andReturn()
      .response.status
      .let { it.assert.isEqualTo(404) }
  }

  @Test
  fun `consent rejects a project the user has no access to`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    driver
      .submitConsent(pending, projectId = otherProjectId)
      .andReturn()
      .response.status.assert
      .isEqualTo(403)
    driver
      .submitConsent(pending, projectId = INACCESSIBLE_PROJECT_ID)
      .andReturn()
      .response.status.assert
      .isEqualTo(403)
  }

  @Test
  fun `an organization chosen on the consent screen is bound to the grant`() {
    val grant = stored(accessTokenFor(projectId = null, organizationId = ownOrganizationId))

    grant.organizationId.assert.isEqualTo(ownOrganizationId)
    grant.boundProjectIds().assert.isNull()
  }

  @Test
  fun `a project chosen inside the chosen organization binds both`() {
    val grant = stored(accessTokenFor(projectId = testData.project.id, organizationId = ownOrganizationId))

    grant.organizationId.assert.isEqualTo(ownOrganizationId)
    grant.boundProjectIds().assert.containsExactly(testData.project.id)
  }

  @Test
  fun `a consent naming no organization binds the grant to none`() {
    stored(accessToken(projectId = null)).organizationId.assert.isNull()
    stored(accessToken(projectId = testData.project.id)).organizationId.assert.isNull()
  }

  @Test
  fun `consent refuses an organization the user cannot see and binds nothing`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)

    listOf(testData.hiddenOrganization.id, INACCESSIBLE_ORGANIZATION_ID).forEach { organizationId ->
      val response = driver.submitConsent(pending, organizationId = organizationId).andReturn().response
      response.status.assert.isEqualTo(403)
      response.contentAsString.assert.contains(Message.USER_CANNOT_VIEW_THIS_ORGANIZATION.code)
    }
    assertNothingBound()
  }

  @Test
  fun `consent refuses a project outside the chosen organization and binds nothing`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)

    val response =
      driver
        .submitConsent(pending, projectId = publicProjectId, organizationId = ownOrganizationId)
        .andReturn()
        .response

    response.status.assert.isEqualTo(400)
    response.contentAsString.assert.contains(Message.OAUTH_PROJECT_NOT_IN_ORGANIZATION.code)
    assertNothingBound()
  }

  @Test
  fun `a refresh keeps the organization the consent bound`() {
    val otherOrganizationId = testData.publicProject.organizationOwner.id
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val first = tokenFrom(pending, projectId = null, organizationId = otherOrganizationId)
    apiRequest(first.get("access_token").asString()).andIsForbidden

    val refreshed = json(driver.refresh(first.get("refresh_token").asString(), CLIENT_ID))

    val accessToken = refreshed.get("access_token").asString()
    stored(accessToken).organizationId.assert.isEqualTo(otherOrganizationId)
    apiRequest(accessToken).andIsForbidden
  }

  @Test
  fun `a grant bound to a selected project drops project creation from what was approved`() {
    val scopes = listOf("translations.view", "organization-projects.create")
    val scope = scopes.joinToString(" ")

    val single = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = scope)
    val singleToken = tokenFrom(single, scopes, projectId = testData.project.id).get("access_token").asString()
    stored(singleToken).issuedTokenScopeValues.assert.containsExactly("translations.view")

    val all = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = scope)
    val allToken = tokenFrom(all, scopes, projectId = null).get("access_token").asString()
    stored(allToken).issuedTokenScopeValues.assert.containsExactlyInAnyOrderElementsOf(scopes)
  }

  @Test
  fun `organization scopes for a selected project bind the grant to that project's organization`() {
    val scopes = listOf("translations.view", "organization-glossaries.manage")
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = scopes.joinToString(" "))

    val token = tokenFrom(pending, scopes, projectId = testData.project.id).get("access_token").asString()

    stored(token).organizationId.assert.isEqualTo(ownOrganizationId)
  }

  @Test
  fun `consent-info says which requested organization scopes each organization role holds`() {
    val jwt = jwt()
    val scope = "keys.view organization-glossaries.manage organization-projects.create"
    val info = consentInfo(jwt, driver.startPendingConsent(jwt, CLIENT_ID, REDIRECT, scope = scope).state)

    val byRole = info.get("organizationScopesByRole")
    val both = """["organization-glossaries.manage","organization-projects.create"]"""
    byRole
      .get("MEMBER")
      .toString()
      .assert
      .isEqualTo("[]")
    byRole
      .get("MAINTAINER")
      .toString()
      .assert
      .isEqualTo(both)
    byRole
      .get("OWNER")
      .toString()
      .assert
      .isEqualTo(both)
  }

  private val ownOrganizationId get() = testData.project.organizationOwner.id

  private fun accessTokenFor(
    projectId: Long?,
    organizationId: Long,
  ): String {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    return tokenFrom(pending, projectId = projectId, organizationId = organizationId).get("access_token").asString()
  }

  private fun assertNothingBound() {
    val grant = repository.findAll().single { it.userAccount.id == testData.user.id }
    grant.projectSelection.assert.isNull()
    grant.organizationId.assert.isNull()
    grant.codeHash.assert.isNull()
  }

  @Test
  fun `the browser extension's sign-in for a hinted project yields a token for it with every requested scope`() {
    val jwt = jwt()
    val projectId = testData.project.id
    val pending =
      driver.startPendingConsent(
        jwt,
        CLIENT_ID,
        REDIRECT,
        scope = BROWSER_EXTENSION_SCOPES.joinToString(" "),
        hintProjectId = projectId,
      )

    val info = consentInfo(jwt, pending.state)
    info
      .get("organizationScopes")
      .toString()
      .assert
      .isEqualTo("[]")
    info
      .get("requiredScopes")
      .toString()
      .assert
      .isEqualTo("""["keys.view","translations.view"]""")
    info
      .get("project")
      .get("id")
      .asLong()
      .assert
      .isEqualTo(projectId)

    val tokens = tokenFrom(pending, approvedScopes = BROWSER_EXTENSION_SCOPES, projectId = projectId)
    val refreshed = json(driver.refresh(tokens.get("refresh_token").asString(), CLIENT_ID))

    listOf(tokens, refreshed).forEach { response ->
      response
        .get("scope")
        .asString()
        .split(" ")
        .assert
        .containsExactlyInAnyOrderElementsOf(BROWSER_EXTENSION_SCOPES)
      response
        .get("project_id")
        .asLong()
        .assert
        .isEqualTo(projectId)
    }
    stored(refreshed.get("access_token").asString())
      .organizationId.assert
      .isNull()
  }

  companion object {
    private const val INACCESSIBLE_ORGANIZATION_ID = 9_999_999L

    // What the published Chrome plugin requests (chrome-plugin src/constants.ts OAUTH_SCOPES).
    private val BROWSER_EXTENSION_SCOPES =
      listOf(
        "keys.view",
        "translations.view",
        "translations.edit",
        "translations.state-edit",
        "translations.suggest",
        "translation-suggestions.own-access",
        "translation-suggestions.manage",
        "keys.create",
        "keys.edit",
        "screenshots.view",
        "screenshots.upload",
        "screenshots.delete",
      )
  }
}
