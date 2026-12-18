package io.tolgee.ee.api.v2.controllers

import io.tolgee.constants.Feature
import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.SsoTestData
import io.tolgee.ee.component.PublicEnabledFeaturesProvider
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsBadRequest
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsOk
import io.tolgee.service.TenantService
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class SsoProviderControllerTest : AuthorizedControllerTest() {
  private lateinit var testData: SsoTestData

  @Autowired
  private lateinit var enabledFeaturesProvider: PublicEnabledFeaturesProvider

  @Autowired
  private lateinit var tenantService: TenantService

  @BeforeEach
  fun setup() {
    enabledFeaturesProvider.forceEnabled = setOf(Feature.SSO)
    tolgeeProperties.authentication.ssoOrganizations.enabled = true
    testData = SsoTestData()
    testDataService.saveTestData(testData.root)
    this.userAccount = testData.userAdmin
  }

  @AfterEach
  fun tearDown() {
    testDataService.cleanTestData(testData.root)
    enabledFeaturesProvider.forceEnabled = null
    tolgeeProperties.authentication.ssoOrganizations.enabled = false
  }

  @Test
  fun `creates and returns sso provider`() {
    performAuthPut(
      ssoUrl,
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)
    performAuthGet(ssoUrl)
      .andIsOk
      .andAssertThatJson {
        node("domain").isEqualTo("google")
        node("clientId").isEqualTo("dummy_client_id")
        node("clientSecretSet").isEqualTo(true)
        node("authorizationUri").isEqualTo("https://dummy-url.com")
        node("tokenUri").isEqualTo("tokenUri")
        node("enabled").isEqualTo(true)
        node("force").isEqualTo(false)
      }
  }

  @Test
  fun `allows organization admin to modify tenant when domain is unmodified sso provider`() {
    performAuthPut(
      ssoUrl,
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)

    performAuthPut(
      ssoUrl,
      requestTenant1(),
    ).andIsOk

    performAuthGet(ssoUrl)
      .andIsOk
      .andAssertThatJson {
        node("domain").isEqualTo("google")
        node("clientId").isEqualTo("dummy_client_id1")
        node("clientSecretSet").isEqualTo(true)
        node("authorizationUri").isEqualTo("https://dummy-url1.com")
        node("tokenUri").isEqualTo("tokenUri1")
        node("enabled").isEqualTo(true)
        node("force").isEqualTo(true)
      }
  }

  @Test
  fun `doesn't allow organization admin to modify tenant domain`() {
    performAuthPut(
      ssoUrl,
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)

    performAuthPut(
      ssoUrl,
      requestTenant0(),
    ).andIsForbidden

    performAuthGet(ssoUrl)
      .andIsOk
      .andAssertThatJson {
        node("domain").isEqualTo("google")
        node("clientId").isEqualTo("dummy_client_id")
        node("clientSecretSet").isEqualTo(true)
        node("authorizationUri").isEqualTo("https://dummy-url.com")
        node("tokenUri").isEqualTo("tokenUri")
        node("enabled").isEqualTo(true)
      }
  }

  @Test
  fun `always creates sso provider when disabled`() {
    performAuthPut(
      ssoUrl,
      requestTenant2(),
    ).andIsOk

    loginAsUser(testData.user)
    performAuthGet(ssoUrl)
      .andIsOk
      .andAssertThatJson {
        node("domain").isEqualTo("")
        node("clientId").isEqualTo("")
        node("clientSecretSet").isEqualTo(false)
        node("authorizationUri").isEqualTo("")
        node("tokenUri").isEqualTo("")
        node("enabled").isEqualTo(false)
      }
  }

  @Test
  fun `never returns the stored client secret`() {
    performAuthPut(
      ssoUrl,
      requestTenant(),
    ).andIsOk.andAssertThatJson { node("clientSecret").isAbsent() }

    performAuthGet(ssoUrl)
      .andIsOk
      .andAssertThatJson {
        node("clientSecret").isAbsent()
        node("clientSecretSet").isEqualTo(true)
      }
  }

  @Test
  fun `update with empty client secret keeps the stored secret`() {
    performAuthPut(ssoUrl, requestTenant()).andIsOk

    performAuthPut(ssoUrl, requestTenant() + mapOf("clientSecret" to "")).andIsOk

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `token uri differing only by a trailing slash still keeps the stored secret`() {
    performAuthPut(ssoUrl, requestTenant()).andIsOk

    performAuthPut(ssoUrl, requestTenant() + mapOf("clientSecret" to "", "tokenUri" to "tokenUri/")).andIsOk

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `disabling sso with an empty client secret keeps the stored secret`() {
    performAuthPut(ssoUrl, requestTenant()).andIsOk

    performAuthPut(ssoUrl, requestTenant() + mapOf("enabled" to false, "clientSecret" to "")).andIsOk

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `creating an enabled sso provider without a client secret is refused`() {
    performAuthPut(ssoUrl, requestTenant() + mapOf("clientSecret" to ""))
      .andIsBadRequest
      .andHasErrorMessage(Message.CANNOT_SET_SSO_PROVIDER_MISSING_FIELDS)
  }

  @Test
  fun `update changing the token uri requires the client secret again`() {
    performAuthPut(ssoUrl, requestTenant()).andIsOk

    performAuthPut(
      ssoUrl,
      requestTenant() + mapOf("clientSecret" to "", "tokenUri" to "https://attacker.example.com/token"),
    ).andIsBadRequest.andHasErrorMessage(Message.CANNOT_SET_SSO_PROVIDER_MISSING_FIELDS)

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `update with new client secret replaces the stored secret`() {
    performAuthPut(ssoUrl, requestTenant()).andIsOk

    performAuthPut(
      ssoUrl,
      requestTenant() + mapOf("clientSecret" to "newSecret"),
    ).andIsOk

    storedClientSecret().assert.isEqualTo("newSecret")
  }

  private val ssoUrl get() = "/v2/organizations/${testData.organization.id}/sso"

  private fun storedClientSecret() = tenantService.getTenant(testData.organization.id).clientSecret

  @Test
  fun `does not allow to save invalid sso provider #1`() {
    performAuthPut(
      ssoUrl,
      requestTenantInvalid1(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #2`() {
    performAuthPut(
      ssoUrl,
      requestTenantInvalid2(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #3`() {
    performAuthPut(
      ssoUrl,
      requestTenantInvalid3(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #4`() {
    performAuthPut(
      ssoUrl,
      requestTenantInvalid4(),
    ).andIsBadRequest
  }

  @Test
  fun `fails if user is not owner of organization`() {
    this.userAccount = testData.userNotOwner
    loginAsUser(testData.userNotOwner.username)
    performAuthPut(
      ssoUrl,
      requestTenant(),
    ).andIsForbidden
  }

  fun requestTenant() =
    mapOf(
      "domain" to "google",
      "clientId" to "dummy_client_id",
      "clientSecret" to "clientSecret",
      "authorizationUri" to "https://dummy-url.com",
      "tokenUri" to "tokenUri",
      "enabled" to true,
    )

  fun requestTenant0() =
    mapOf(
      "domain" to "googleModified",
      "clientId" to "dummy_client_id1",
      "clientSecret" to "clientSecret1",
      "authorizationUri" to "https://dummy-url1.com",
      "tokenUri" to "tokenUri1",
      "enabled" to true,
      "force" to true,
    )

  fun requestTenant1() =
    mapOf(
      "domain" to "google",
      "clientId" to "dummy_client_id1",
      "clientSecret" to "clientSecret1",
      "authorizationUri" to "https://dummy-url1.com",
      "tokenUri" to "tokenUri1",
      "enabled" to true,
      "force" to true,
    )

  fun requestTenant2() =
    mapOf(
      "domain" to "",
      "clientId" to "",
      "clientSecret" to "",
      "authorizationUri" to "",
      "tokenUri" to "",
      "enabled" to false,
    )

  fun requestTenantInvalid1() =
    mapOf(
      "domain" to "",
      "clientId" to "dummy_client_id",
      "clientSecret" to "clientSecret",
      "authorizationUri" to "https://dummy-url.com",
      "tokenUri" to "tokenUri",
      "enabled" to true,
    )

  fun requestTenantInvalid2() =
    mapOf(
      "domain" to "google",
      "clientId" to "",
      "clientSecret" to "",
      "authorizationUri" to "",
      "tokenUri" to "",
      "enabled" to true,
    )

  fun requestTenantInvalid3() =
    mapOf(
      "enabled" to true,
    )

  fun requestTenantInvalid4() =
    mapOf(
      "domain" to "asdfasdf00".repeat(26),
      "clientId" to "dummy_client_id",
      "clientSecret" to "clientSecret",
      "authorizationUri" to "https://dummy-url.com",
      "tokenUri" to "tokenUri",
      "enabled" to true,
    )
}
