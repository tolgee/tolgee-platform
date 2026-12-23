package io.tolgee.security

import io.tolgee.development.testDataBuilder.data.ProjectApiKeyAdminRightsTestData
import io.tolgee.testing.AuthorizedControllerTest
import io.tolgee.testing.assert
import org.apache.catalina.valves.RemoteIpValve
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.tomcat.TomcatWebServer
import org.springframework.boot.tomcat.autoconfigure.TomcatServerProperties
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

/** MockMvc cannot cover this: only a real Tomcat has the valve which rewrites the remote address. */
@SpringBootTest(
  webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
  properties = [
    "spring.main.cloud-platform=kubernetes",
    "tolgee.websocket.use-redis=false",
  ],
)
class AdminAccessOnKubernetesHttpTest : AuthorizedControllerTest() {
  @LocalServerPort
  private var port: Int = 0

  @Autowired
  private lateinit var webServerContext: ServletWebServerApplicationContext

  @Autowired
  private lateinit var tomcatProperties: TomcatServerProperties

  private lateinit var testData: ProjectApiKeyAdminRightsTestData

  @BeforeEach
  fun setup() {
    testData = ProjectApiKeyAdminRightsTestData()
    testDataService.saveTestData(testData.root)
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf(VPN_IP)
  }

  @AfterEach
  fun cleanup() {
    tolgeeProperties.authentication.adminAccess.allowedIps = listOf()
    tolgeeProperties.trustedProxies = listOf()
    testDataService.cleanTestData(testData.root)
  }

  @Test
  fun `ignores X-Forwarded-For from a private address which is not a trusted proxy`() {
    adminStatus(forwardedFor = VPN_IP).assert.isEqualTo(403)
  }

  @Test
  fun `does not skip a private address which is not a trusted proxy`() {
    tolgeeProperties.trustedProxies = LOOPBACK
    adminStatus(forwardedFor = "$VPN_IP, 10.1.1.1").assert.isEqualTo(403)
  }

  @Test
  fun `allows the address reported by a trusted proxy`() {
    tolgeeProperties.trustedProxies = LOOPBACK
    adminStatus(forwardedFor = VPN_IP).assert.isEqualTo(200)
  }

  @Test
  fun `the original connection is captured before the remote IP valve, which keeps its Spring Boot settings`() {
    val valves =
      (webServerContext.webServer as TomcatWebServer)
        .tomcat.engine.pipeline.valves
        .toList()
    val remoteIpValve = valves.filterIsInstance<RemoteIpValve>().single()
    valves
      .indexOfFirst { it.javaClass.simpleName == "OriginalConnectionValve" }
      .assert
      .isBetween(0, valves.indexOf(remoteIpValve) - 1)
    remoteIpValve.remoteIpHeader.assert.isEqualTo("X-Forwarded-For")
    remoteIpValve.protocolHeader.assert.isEqualTo("X-Forwarded-Proto")
    remoteIpValve.hostHeader.assert.isEqualTo("X-Forwarded-Host")
    remoteIpValve.portHeader.assert.isEqualTo("X-Forwarded-Port")
    remoteIpValve.internalProxies.assert.isEqualTo(tomcatProperties.remoteip.internalProxies)
  }

  private fun adminStatus(forwardedFor: String): Int {
    val request =
      HttpRequest
        .newBuilder(URI("http://localhost:$port/v2/administration/organizations"))
        .header("Authorization", "Bearer ${generateJwtToken(testData.outsideAdmin.id)}")
        .header("X-Forwarded-For", forwardedFor)
        .build()
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode()
  }

  private companion object {
    const val VPN_IP = "203.0.113.7"
    val LOOPBACK = listOf("127.0.0.1", "::1")
  }
}
