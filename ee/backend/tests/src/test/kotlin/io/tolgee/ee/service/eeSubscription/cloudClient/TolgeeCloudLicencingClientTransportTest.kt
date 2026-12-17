package io.tolgee.ee.service.eeSubscription.cloudClient

import com.sun.net.httpserver.HttpServer
import io.tolgee.api.EeSubscriptionDto
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.ee.EeProperties
import io.tolgee.util.SsrfSafeRequestFactoryProvider
import io.tolgee.util.UrlSecurity
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.assertTimeoutPreemptively
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientResponseException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.time.Duration
import java.util.Date
import kotlin.concurrent.thread

class TolgeeCloudLicencingClientTransportTest {
  @Test
  fun `gives up on a licence server that accepts the connection and never answers`() {
    ServerSocket(0).use { silentServer ->
      thread(isDaemon = true) { runCatching { silentServer.accept() } }
      val client = client(port = silentServer.localPort)

      val thrown =
        assertTimeoutPreemptively<ResourceAccessException>(Duration.ofSeconds(10)) {
          assertThrows<ResourceAccessException> {
            client.reportUsageRemote(subscription(), keys = 1, seats = null)
          }
        }
      assertThat(thrown).rootCause().isInstanceOf(SocketTimeoutException::class.java)
    }
  }

  @Test
  fun `does not take a redirect from the licence server for an accepted report`() {
    val redirectingServer = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    redirectingServer.createContext("/") { exchange ->
      exchange.responseHeaders.add("Location", "https://licence.example.com/v2/public/licensing/report-usage")
      exchange.sendResponseHeaders(301, -1)
      exchange.close()
    }
    redirectingServer.start()
    try {
      val thrown =
        assertThrows<RestClientResponseException> {
          client(port = redirectingServer.address.port).reportUsageRemote(subscription(), keys = 1, seats = null)
        }
      assertThat(thrown.statusCode.value()).isEqualTo(301)
    } finally {
      redirectingServer.stop(0)
    }
  }

  private fun client(port: Int): TolgeeCloudLicencingClient {
    val tolgeeProperties = TolgeeProperties()
    return TolgeeCloudLicencingClientConfiguration().tolgeeCloudLicencingClient(
      EeProperties(
        licenseServer = "http://localhost:$port",
        licenseServerResponseTimeoutInMs = 500,
      ),
      SsrfSafeRequestFactoryProvider(UrlSecurity(tolgeeProperties), tolgeeProperties),
    )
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
