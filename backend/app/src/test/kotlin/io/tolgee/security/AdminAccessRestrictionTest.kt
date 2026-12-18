package io.tolgee.security

import io.tolgee.constants.Message
import io.tolgee.development.testDataBuilder.data.ProjectApiKeyAdminRightsTestData
import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andHasErrorMessage
import io.tolgee.fixtures.andIsForbidden
import io.tolgee.fixtures.andIsNotFound
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.model.UserAccount
import io.tolgee.model.enums.UserSessionType
import io.tolgee.security.PAT_PREFIX
import io.tolgee.testing.AuthorizedControllerTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get

@AutoConfigureMockMvc
class AdminAccessRestrictionTest : AuthorizedControllerTest() {
  private lateinit var testData: ProjectApiKeyAdminRightsTestData

  private val properties get() = tolgeeProperties.authentication.adminAccess

  @BeforeEach
  fun setup() {
    testData = ProjectApiKeyAdminRightsTestData()
    properties.allowedIps = listOf(VPN_IP)
    tolgeeProperties.trustedProxies = listOf(PROXY_IP)
  }

  @AfterEach
  fun cleanup() {
    properties.allowedIps = listOf()
    tolgeeProperties.trustedProxies = listOf()
    properties.blockedMessage = null
    testDataService.cleanTestData(testData.root)
  }

  private fun saveTestData() {
    testDataService.saveTestData(testData.root)
  }

  @Test
  fun `allows admin and supporter from the allowed address`() {
    saveTestData()
    request(ADMIN_URL, testData.outsideAdmin, VPN_IP).andIsOk
    request(ADMIN_URL, testData.outsideSupporter, VPN_IP).andIsOk
    request(ADMIN_URL, testData.outsideAdmin, PROXY_IP, forwardedFor = VPN_IP).andIsOk
  }

  @Test
  fun `blocks admin and supporter from other addresses`() {
    saveTestData()
    listOf(testData.outsideAdmin, testData.outsideSupporter).forEach {
      request(ADMIN_URL, it, OTHER_IP).andIsForbidden.andHasErrorMessage(Message.ADMIN_ACCESS_NOT_ALLOWED_FROM_IP)
    }
    request("/v2/ee-license/info", testData.outsideAdmin, OTHER_IP)
      .andIsForbidden
      .andHasErrorMessage(Message.ADMIN_ACCESS_NOT_ALLOWED_FROM_IP)
  }

  @Test
  fun `personal access token of an admin has no reach into projects of others from other addresses`() {
    val pat = testData.addOutsideAdminPat()
    saveTestData()
    val credential = "X-API-Key" to PAT_PREFIX + pat.token
    request(projectUrl, credential, VPN_IP).andIsOk
    request(projectUrl, credential, OTHER_IP).andIsNotFound
  }

  @Test
  fun `blocks before asking for super authentication`() {
    saveTestData()
    val token = jwtService.emitToken(testData.outsideAdmin.id, type = UserSessionType.TEST, isSuper = false)
    request(ADMIN_URL, token, OTHER_IP)
      .andIsForbidden
      .andHasErrorMessage(Message.ADMIN_ACCESS_NOT_ALLOWED_FROM_IP)
  }

  @Test
  fun `does not trust a forged X-Forwarded-For`() {
    saveTestData()
    request(ADMIN_URL, testData.outsideAdmin, OTHER_IP, forwardedFor = VPN_IP).andIsForbidden
    request(ADMIN_URL, testData.outsideAdmin, PROXY_IP, forwardedFor = "$VPN_IP, $OTHER_IP").andIsForbidden
  }

  @Test
  fun `changes nothing when not configured`() {
    saveTestData()
    properties.allowedIps = listOf()
    request(ADMIN_URL, testData.outsideAdmin, OTHER_IP).andIsOk
    request(projectUrl, testData.outsideAdmin, OTHER_IP).andIsOk
    request(projectUrl, impersonationToken(), OTHER_IP).andIsOk
  }

  @Test
  fun `admin has no reach into projects and organizations of others from other addresses`() {
    saveTestData()
    request(projectUrl, testData.outsideAdmin, VPN_IP).andIsOk
    request(organizationProjectsUrl, testData.outsideAdmin, VPN_IP).andIsOk

    listOf(testData.outsideAdmin, testData.outsideSupporter).forEach {
      request(projectUrl, it, OTHER_IP).andIsNotFound
      request("$projectUrl/translations", it, OTHER_IP).andIsNotFound
      request(organizationProjectsUrl, it, OTHER_IP).andIsNotFound
    }
  }

  @Test
  fun `project list does not reveal private projects next to a public one`() {
    testData.addPrivateProjectNextToPublicOne()
    saveTestData()

    request(organizationProjectsUrl, testData.outsideAdmin, VPN_IP).andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(2)
    }
    request(organizationProjectsUrl, testData.outsideAdmin, OTHER_IP).andIsOk.andAssertThatJson {
      node("page.totalElements").isEqualTo(1)
    }
  }

  @Test
  fun `admin keeps the access given by membership`() {
    saveTestData()
    request(projectUrl, testData.memberAdmin, OTHER_IP).andIsOk.andAssertThatJson {
      node("computedPermission.origin").isEqualTo("DIRECT")
    }
  }

  @Test
  fun `rejects an impersonation token from other addresses`() {
    saveTestData()
    request(projectUrl, impersonationToken(), VPN_IP).andIsOk
    request(projectUrl, impersonationToken(), OTHER_IP)
      .andIsForbidden
      .andHasErrorMessage(Message.ADMIN_ACCESS_NOT_ALLOWED_FROM_IP)
  }

  @Test
  fun `keeps the preferred organization which the admin can only see from the allowed address`() {
    testData.preferProjectOrganizationByOutsideAdmin()
    saveTestData()
    val organization = testData.projectBuilder.self.organizationOwner

    request(INITIAL_DATA_URL, testData.outsideAdmin, OTHER_IP).andIsOk.andAssertThatJson {
      node("preferredOrganization.id").isNotEqualTo(organization.id)
    }
    request(INITIAL_DATA_URL, testData.outsideAdmin, VPN_IP).andIsOk.andAssertThatJson {
      node("preferredOrganization.id").isEqualTo(organization.id)
    }
  }

  @Test
  fun `admin cannot get an organization from other addresses when users cannot create them`() {
    val admin = testData.addAdminWithoutOrganization()
    saveTestData()
    val originalValue = tolgeeProperties.authentication.userCanCreateOrganizations
    tolgeeProperties.authentication.userCanCreateOrganizations = false
    try {
      request(INITIAL_DATA_URL, admin, OTHER_IP).andIsOk.andAssertThatJson {
        node("preferredOrganization").isNull()
      }
      request(INITIAL_DATA_URL, admin, VPN_IP).andIsOk.andAssertThatJson {
        node("preferredOrganization").isObject
      }
    } finally {
      tolgeeProperties.authentication.userCanCreateOrganizations = originalValue
    }
  }

  @Test
  fun `initial data tells the admin about the block`() {
    saveTestData()
    properties.blockedMessage = "Connect to the VPN"
    request(INITIAL_DATA_URL, testData.outsideAdmin, OTHER_IP).andIsOk.andAssertThatJson {
      node("authInfo.isAdminAccessBlocked").isEqualTo(true)
      node("authInfo.adminAccessBlockedMessage").isEqualTo("Connect to the VPN")
    }
    request(INITIAL_DATA_URL, testData.outsideAdmin, VPN_IP).andIsOk.andAssertThatJson {
      node("authInfo.isAdminAccessBlocked").isEqualTo(false)
      node("authInfo.adminAccessBlockedMessage").isNull()
    }
  }

  private val projectUrl get() = "/v2/projects/${testData.projectBuilder.self.id}"

  private val organizationProjectsUrl
    get() = "/v2/organizations/${testData.projectBuilder.self.organizationOwner.id}/projects"

  private fun impersonationToken() =
    jwtService.emitToken(
      testData.user.id,
      type = UserSessionType.TEST,
      actingAsUserAccountId = testData.outsideAdmin.id,
      isSuper = true,
    )

  private fun request(
    url: String,
    user: UserAccount,
    remoteIp: String,
    forwardedFor: String? = null,
  ) = request(url, jwtService.emitToken(user.id, type = UserSessionType.TEST, isSuper = true), remoteIp, forwardedFor)

  private fun request(
    url: String,
    token: String,
    remoteIp: String,
    forwardedFor: String? = null,
  ) = request(url, "Authorization" to "Bearer $token", remoteIp, forwardedFor)

  private fun request(
    url: String,
    credential: Pair<String, String>,
    remoteIp: String,
    forwardedFor: String? = null,
  ): ResultActions {
    val builder =
      get(url)
        .header(credential.first, credential.second)
        .with { it.apply { remoteAddr = remoteIp } }
    forwardedFor?.let { builder.header("X-Forwarded-For", it) }
    return mvc.perform(builder)
  }

  companion object {
    private const val VPN_IP = "203.0.113.7"
    private const val PROXY_IP = "10.20.4.0"
    private const val OTHER_IP = "198.51.100.1"
    private const val ADMIN_URL = "/v2/administration/organizations"
    private const val INITIAL_DATA_URL = "/v2/public/initial-data"
  }
}
