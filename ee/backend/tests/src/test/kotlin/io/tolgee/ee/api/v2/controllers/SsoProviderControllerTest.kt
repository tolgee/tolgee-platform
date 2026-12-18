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
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)
    performAuthGet("/v2/organizations/${testData.organization.id}/sso")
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
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)

    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant1(),
    ).andIsOk

    performAuthGet("/v2/organizations/${testData.organization.id}/sso")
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
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant(),
    ).andIsOk

    loginAsUser(testData.user)

    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant0(),
    ).andIsForbidden

    performAuthGet("/v2/organizations/${testData.organization.id}/sso")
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
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant2(),
    ).andIsOk

    loginAsUser(testData.user)
    performAuthGet("/v2/organizations/${testData.organization.id}/sso")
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
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant(),
    ).andIsOk.andAssertThatJson { node("clientSecret").isAbsent() }

    performAuthGet("/v2/organizations/${testData.organization.id}/sso")
      .andIsOk
      .andAssertThatJson {
        node("clientSecret").isAbsent()
        node("clientSecretSet").isEqualTo(true)
      }
  }

  @Test
  fun `update with empty client secret keeps the stored secret`() {
    performAuthPut("/v2/organizations/${testData.organization.id}/sso", requestTenant()).andIsOk

    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant() + mapOf("clientId" to "changed_client_id", "clientSecret" to "", "tokenUri" to "tokenUri/"),
    ).andIsOk

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `update changing the token uri requires the client secret again`() {
    performAuthPut("/v2/organizations/${testData.organization.id}/sso", requestTenant()).andIsOk

    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant() + mapOf("clientSecret" to "", "tokenUri" to "https://attacker.example.com/token"),
    ).andIsBadRequest.andHasErrorMessage(Message.CANNOT_SET_SSO_PROVIDER_MISSING_FIELDS)

    storedClientSecret().assert.isEqualTo("clientSecret")
  }

  @Test
  fun `update with new client secret replaces the stored secret`() {
    performAuthPut("/v2/organizations/${testData.organization.id}/sso", requestTenant()).andIsOk

    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenant() + mapOf("clientSecret" to "newSecret"),
    ).andIsOk

    storedClientSecret().assert.isEqualTo("newSecret")
  }

  private fun storedClientSecret() = tenantService.getTenant(testData.organization.id).clientSecret

  @Test
  fun `does not allow to save invalid sso provider #1`() {
    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenantInvalid1(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #2`() {
    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenantInvalid2(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #3`() {
    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenantInvalid3(),
    ).andIsBadRequest
  }

  @Test
  fun `does not allow to save invalid sso provider #4`() {
    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
      requestTenantInvalid4(),
    ).andIsBadRequest
  }

  @Test
  fun `fails if user is not owner of organization`() {
    this.userAccount = testData.userNotOwner
    loginAsUser(testData.userNotOwner.username)
    performAuthPut(
      "/v2/organizations/${testData.organization.id}/sso",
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
