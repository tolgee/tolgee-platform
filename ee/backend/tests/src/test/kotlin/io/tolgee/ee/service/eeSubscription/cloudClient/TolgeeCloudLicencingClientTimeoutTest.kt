package io.tolgee.ee.service.eeSubscription.cloudClient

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
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.time.Duration
import java.util.Date
import kotlin.concurrent.thread

class TolgeeCloudLicencingClientTimeoutTest {
  @Test
  fun `gives up on a licence server that accepts the connection and never answers`() {
    ServerSocket(0).use { silentServer ->
      thread(isDaemon = true) { runCatching { silentServer.accept() } }
      val tolgeeProperties = TolgeeProperties()
      val client =
        TolgeeCloudLicencingClientConfiguration().tolgeeCloudLicencingClient(
          EeProperties(
            licenseServer = "http://localhost:${silentServer.localPort}",
            licenseServerResponseTimeoutInMs = 500,
          ),
          SsrfSafeRequestFactoryProvider(UrlSecurity(tolgeeProperties), tolgeeProperties),
        )

      val thrown =
        assertTimeoutPreemptively<ResourceAccessException>(Duration.ofSeconds(10)) {
          assertThrows<ResourceAccessException> {
            client.reportUsageRemote(subscription(), keys = 1, seats = null)
          }
        }
      assertThat(thrown).rootCause().isInstanceOf(SocketTimeoutException::class.java)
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
