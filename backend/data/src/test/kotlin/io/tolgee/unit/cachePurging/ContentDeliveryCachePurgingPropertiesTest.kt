package io.tolgee.unit.cachePurging

import io.tolgee.configuration.tolgee.ContentDeliveryCachePurgingProperties
import io.tolgee.configuration.tolgee.all
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ContentDeliveryCachePurgingPropertiesTest {
  @Test
  fun `all returns every nested provider config`() {
    val properties = ContentDeliveryCachePurgingProperties()

    assertThat(properties.all()).contains(
      properties.azureFrontDoor,
      properties.cloudflare,
      properties.awsCloudfront,
      properties.bunny,
    )
  }
}
