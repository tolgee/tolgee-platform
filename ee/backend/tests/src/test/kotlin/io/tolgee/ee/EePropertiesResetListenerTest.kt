package io.tolgee.ee

import io.tolgee.AbstractSpringTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder
import org.springframework.beans.factory.annotation.Autowired

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class EePropertiesResetListenerTest : AbstractSpringTest() {
  @Autowired
  lateinit var eeProperties: EeProperties

  @Test
  @Order(1)
  fun `step 1 sets scheduledReportingEnabled, false in the test yaml, to true`() {
    assertThat(eeProperties.scheduledReportingEnabled).isFalse()
    eeProperties.scheduledReportingEnabled = true
  }

  @Test
  @Order(2)
  fun `step 2 scheduledReportingEnabled set to true by step 1 is back at the yaml value`() {
    assertThat(eeProperties.scheduledReportingEnabled).isFalse()
  }
}
