package io.tolgee.ee.service.eeSubscription.cloudClient

import io.tolgee.AbstractSpringTest
import io.tolgee.api.EeSubscriptionDto
import io.tolgee.ee.EeProperties
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.web.client.ResourceAccessException
import java.net.ServerSocket
import java.net.Socket
import java.time.Duration
import java.util.Date
import kotlin.concurrent.thread

@SpringBootTest(properties = ["tolgee.ee.license-server-response-timeout-in-ms=500"])
class TolgeeCloudLicencingClientTimeoutTest : AbstractSpringTest() {
  @Autowired
  @Qualifier("tolgeeCloudLicencingClient")
  private lateinit var client: TolgeeCloudLicencingClient

  @Autowired
  private lateinit var eeProperties: EeProperties

  private lateinit var originalLicenseServer: String
  private lateinit var silentServer: ServerSocket
  private var acceptedSocket: Socket? = null

  @BeforeEach
  fun setup() {
    originalLicenseServer = eeProperties.licenseServer
    silentServer = ServerSocket(0)
    thread(isDaemon = true) {
      runCatching { acceptedSocket = silentServer.accept() }
    }
    eeProperties.licenseServer = "http://localhost:${silentServer.localPort}"
  }

  @AfterEach
  fun cleanup() {
    eeProperties.licenseServer = originalLicenseServer
    acceptedSocket?.close()
    silentServer.close()
  }

  @Test
  fun `gives up on a licence server that accepts the connection and never answers`() {
    assertTimeoutPreemptively(Duration.ofSeconds(10)) {
      assertThrows<ResourceAccessException> {
        client.reportUsageRemote(subscription(), keys = 1, seats = null)
      }
    }
  }

  private fun subscription() =
    EeSubscriptionDto(
      licenseKey = "mock",
      name = "Plaaan",
      currentPeriodEnd = Date(),
      enabledFeatures = arrayOf(),
      includedKeys = 10,
      includedSeats = 10,
      isPayAsYouGo = true,
      keysLimit = 10,
      seatsLimit = 10,
    )
}
