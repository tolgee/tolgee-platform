package io.tolgee.util

import io.tolgee.configuration.tolgee.AuthenticationProperties
import io.tolgee.configuration.tolgee.SessionAuditProperties
import io.tolgee.configuration.tolgee.TolgeeProperties
import io.tolgee.testing.assert
import org.junit.jupiter.api.Test

class GeoIpResolverTest {
  @Test
  fun `returns null instead of failing when no database is configured`() {
    val resolver = resolverWithoutDatabase()

    resolver.resolve("8.8.8.8").assert.isNull()
    resolver.resolve("2001:4860:4860::8888").assert.isNull()
    resolver.resolve(null).assert.isNull()
  }

  private fun resolverWithoutDatabase(): GeoIpResolver {
    val properties =
      TolgeeProperties().apply {
        authentication = AuthenticationProperties().apply { sessionAudit = SessionAuditProperties() }
      }
    return GeoIpResolver(properties)
  }
}
