package io.tolgee.security.oauth2

import io.tolgee.configuration.tolgee.OAuth2ServerProperties
import io.tolgee.security.oauth2.cimd.CimdDocument
import io.tolgee.security.oauth2.cimd.CimdDocumentFetcher
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.databind.JsonNode

/**
 * What the consent screen is told about a client that redirects to a website. The document fetch is the only thing
 * stubbed: a test cannot serve a document from a non-loopback https host, and everything after the fetch is real.
 */
@TestPropertySource(
  properties = [
    "tolgee.oauth2.browser-extension-redirect-uris=${OAuth2Constants.OFFICIAL_CHROME_EXTENSION_REDIRECT_URI}",
  ],
)
class OAuth2WebClientConsentTest : AbstractOAuth2FlowTest() {
  @MockitoBean
  @Autowired
  private lateinit var documentFetcher: CimdDocumentFetcher

  @AfterEach
  fun resetVerifiedClients() {
    tolgeeProperties.oauth2.verifiedClientIds = OAuth2ServerProperties().verifiedClientIds
  }

  @Test
  fun `an outside web app that is not listed is unverified, and the screen is told which site gets the code`() {
    val info = consentInfoFor("https://unlisted-agent.example/oauth/client.json")

    info
      .get("verified")
      .asBoolean()
      .assert
      .isFalse()
    info
      .get("redirectHost")
      .asString()
      .assert
      .isEqualTo("unlisted-agent.example")
    info
      .get("redirectsToLocalApp")
      .asBoolean()
      .assert
      .isFalse()
  }

  @Test
  fun `the same kind of app is verified once its exact client id is listed`() {
    val clientId = "https://listed-agent.example/oauth/client.json"
    tolgeeProperties.oauth2.verifiedClientIds = listOf(clientId)

    val info = consentInfoFor(clientId)

    info
      .get("verified")
      .asBoolean()
      .assert
      .isTrue()
    info
      .get("redirectHost")
      .asString()
      .assert
      .isEqualTo("listed-agent.example")
  }

  @Test
  fun `another document on a listed app's host is not verified`() {
    tolgeeProperties.oauth2.verifiedClientIds = listOf("https://shared-host.example/oauth/client.json")

    consentInfoFor("https://shared-host.example/oauth/other-client.json")
      .get("verified")
      .asBoolean()
      .assert
      .isFalse()
  }

  @Test
  fun `the extension's browser-assigned redirect host is not sent to the consent screen`() {
    val pending =
      driver.startPendingConsent(jwt(), CLIENT_ID, OAuth2Constants.OFFICIAL_CHROME_EXTENSION_REDIRECT_URI)

    val info = consentInfo(jwt(), pending.state)

    info
      .get("verified")
      .asBoolean()
      .assert
      .isTrue()
    info
      .get("redirectHost")
      .isNull.assert
      .isTrue()
    info
      .get("clientOrigin")
      .isNull.assert
      .isTrue()
  }

  private fun consentInfoFor(clientId: String): JsonNode {
    val redirect = clientId.substringBefore("/oauth/") + "/callback"
    whenever(documentFetcher.fetch(eq(clientId), any())).thenReturn(
      CimdDocument.Body(
        """{"client_id":"$clientId","client_name":"Web Agent","token_endpoint_auth_method":"none",""" +
          """"redirect_uris":["$redirect"]}""",
      ),
    )
    val pending = driver.startPendingConsent(jwt(), clientId, redirect)
    return consentInfo(jwt(), pending.state)
  }
}
