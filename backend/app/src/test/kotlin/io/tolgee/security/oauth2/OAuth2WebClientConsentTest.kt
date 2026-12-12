package io.tolgee.security.oauth2

import io.tolgee.configuration.tolgee.OAuth2ServerProperties
import io.tolgee.security.oauth2.cimd.CimdClientCache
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

/** Only the document fetch is stubbed: a test cannot serve a document from a non-loopback https host. */
@TestPropertySource(
  properties = [
    "tolgee.oauth2.browser-extension-redirect-uris=${OAuth2Constants.OFFICIAL_CHROME_EXTENSION_REDIRECT_URI}",
  ],
)
class OAuth2WebClientConsentTest : AbstractOAuth2FlowTest() {
  @MockitoBean
  @Autowired
  private lateinit var documentFetcher: CimdDocumentFetcher

  @Autowired
  private lateinit var cimdClientCache: CimdClientCache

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
  fun `the screen is still told which site gets the code once the app's document can no longer be read`() {
    val clientId = "https://vanished-agent.example/oauth/client.json"
    val pending = startPendingConsentFor(clientId)
    whenever(documentFetcher.fetch(eq(clientId), any())).thenReturn(CimdDocument.Unavailable)
    cimdClientCache.invalidate(clientId)

    val info = consentInfo(jwt(), pending.state)

    info
      .get("verified")
      .asBoolean()
      .assert
      .isFalse()
    info
      .get("redirectHost")
      .asString()
      .assert
      .isEqualTo("vanished-agent.example")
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

  private fun consentInfoFor(clientId: String): JsonNode = consentInfo(jwt(), startPendingConsentFor(clientId).state)

  private fun startPendingConsentFor(clientId: String): OAuth2FlowDriver.PendingConsent {
    val redirect = clientId.substringBefore("/oauth/") + "/callback"
    whenever(documentFetcher.fetch(eq(clientId), any())).thenReturn(
      CimdDocument.Body(
        """{"client_id":"$clientId","client_name":"Web Agent","token_endpoint_auth_method":"none",""" +
          """"redirect_uris":["$redirect"]}""",
      ),
    )
    return driver.startPendingConsent(jwt(), clientId, redirect)
  }
}
