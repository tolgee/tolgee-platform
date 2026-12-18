package io.tolgee.security.oauth2

import io.tolgee.constants.Message
import io.tolgee.model.enums.UserSessionType
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

/**
 * The consent submission: who may resolve a pending authorization, what they may approve, and what a denial does.
 */
class OAuth2ConsentConformanceTest : AbstractOAuth2ConformanceTest() {
  private fun consentInfo(state: String) = json(driver.consentInfo(jwt(), state).andReturn())

  @Test
  fun `the consent screen is told when the code goes to something on the user's own machine`() {
    val loopback = driver.startPendingConsent(jwt(), OTHER_CLIENT_ID, OTHER_REDIRECT)

    consentInfo(loopback.state)
      .get("redirectsToLocalApp")
      .asBoolean()
      .assert
      .isTrue()
  }

  @Test
  fun `a redirect to a website is not reported as a local application`() {
    val website = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)

    consentInfo(website.state)
      .get("redirectsToLocalApp")
      .asBoolean()
      .assert
      .isFalse()
  }

  @Test
  fun `the consent screen names no destination site for the clients Tolgee ships`() {
    listOf(CLIENT_ID to REDIRECT, OTHER_CLIENT_ID to OTHER_REDIRECT).forEach { (clientId, redirect) ->
      consentInfo(driver.startPendingConsent(jwt(), clientId, redirect).state)
        .get("redirectHost")
        .isNull.assert
        .isTrue()
    }
  }

  @Test
  fun `denying consent redirects to the client with access_denied and leaves nothing to approve later`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val redirect = driver.consentRedirect(pending, approvedScopes = emptyList())
    redirect.assert.contains("error=access_denied")
    redirect.assert.contains("state=client-state")

    driver
      .submitConsent(pending)
      .andReturn()
      .response.status.assert
      .isEqualTo(404)
  }

  @Test
  fun `consent cannot approve a scope that the authorization request did not ask for`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = "translations.view")
    driver
      .consentRedirect(pending, approvedScopes = listOf("translations.view", "keys.edit"))
      .assert
      .contains("error=invalid_scope")

    driver
      .submitConsent(pending)
      .andReturn()
      .response.status.assert
      .isEqualTo(404)
  }

  @Test
  fun `consent approving only organization scopes for a single project grants nothing and is refused`() {
    val scopes = listOf("organization-glossaries.manage", "organization-projects.create")
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = scopes.joinToString(" "))
    driver
      .consentRedirect(
        pending,
        approvedScopes = scopes,
        projectId = testData.project.id,
      ).assert
      .contains("error=invalid_scope")
  }

  @Test
  fun `consent cannot approve a scope the server dropped as unknown`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT, scope = "translations.view not.a.tolgee.scope")
    driver
      .consentRedirect(pending, approvedScopes = listOf("translations.view", "not.a.tolgee.scope"))
      .assert
      .contains("error=invalid_scope")
  }

  @Test
  fun `consent for a state that matches no pending authorization is refused`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT).copy(state = "not-a-real-state")
    driver
      .submitConsent(pending)
      .andReturn()
      .response.status.assert
      .isEqualTo(404)
  }

  @Test
  fun `approving needs a super token, so a lifted session cannot mint a credential on its own`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val ordinary = pending.copy(jwt = jwtService.emitToken(testData.user.id, type = UserSessionType.TEST))

    driver
      .submitConsent(ordinary)
      .andReturn()
      .response.status.assert
      .isEqualTo(403)
  }

  @Test
  fun `consent from another user cannot approve someone else's pending authorization`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val theirs =
      pending.copy(
        jwt = jwtService.emitToken(testData.otherUser.id, isSuper = true, type = UserSessionType.TEST),
      )
    driver
      .submitConsent(theirs)
      .andReturn()
      .response.status.assert
      .isEqualTo(404)
  }

  @Test
  fun `approving SINGLE_PROJECT without naming a project is refused`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val result =
      driver.submitConsentBody(
        pending,
        """{"state":"${pending.state}","scopes":["translations.view"],"projectScope":"SINGLE_PROJECT"}""",
      )

    result.response.status.assert
      .isEqualTo(400)
    result.response.contentAsString.assert
      .contains(Message.OAUTH_PROJECT_REQUIRED.code)
    driver.consentRedirect(pending, projectId = null).assert.contains("code=")
  }

  @Test
  fun `approving without saying which projects at all is refused`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val result = driver.submitConsentBody(pending, """{"state":"${pending.state}","scopes":["translations.view"]}""")

    result.response.status.assert
      .isEqualTo(400)
    result.response.contentAsString.assert
      .contains(Message.OAUTH_PROJECT_SCOPE_REQUIRED.code)
  }

  @Test
  fun `denying needs no project scope at all`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    val result = driver.submitConsentBody(pending, """{"state":"${pending.state}","scopes":[]}""")

    result.response.status.assert
      .isEqualTo(200)
    result.response.contentAsString.assert
      .contains("access_denied")
  }

  @Test
  fun `a consent state cannot be reused once it has been granted`() {
    val pending = driver.startPendingConsent(jwt(), CLIENT_ID, REDIRECT)
    driver.consentRedirect(pending).assert.contains("code=")
    driver
      .submitConsent(pending)
      .andReturn()
      .response.status.assert
      .isEqualTo(404)
  }
}
