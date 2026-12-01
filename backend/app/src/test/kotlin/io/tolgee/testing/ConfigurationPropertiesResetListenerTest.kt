package io.tolgee.testing

import io.tolgee.AbstractSpringTest
import io.tolgee.configuration.tolgee.GithubAuthenticationProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.MethodOrderer
import org.junit.jupiter.api.Order
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestMethodOrder

@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class ConfigurationPropertiesResetListenerTest : AbstractSpringTest() {
  private var capturedGithub: GithubAuthenticationProperties? = null
  private var baselineClientId: String? = null

  @Test
  @Order(1)
  fun `step 1 sets fakeMtProviders, true in the test yaml, to false`() {
    assertThat(internalProperties.fakeMtProviders).isTrue()
    internalProperties.fakeMtProviders = false
  }

  @Test
  @Order(2)
  fun `step 2 fakeMtProviders set to false by step 1 is back at the yaml value`() {
    assertThat(internalProperties.fakeMtProviders).isTrue()
  }

  @Test
  @Order(3)
  fun `step 3 captures the github properties and sets clientId to leaked`() {
    capturedGithub = tolgeeProperties.authentication.github
    baselineClientId = tolgeeProperties.authentication.github.clientId
    assertThat(baselineClientId).isNotEqualTo("leaked")
    tolgeeProperties.authentication.github.clientId = "leaked"
  }

  @Test
  @Order(4)
  fun `step 4 the github properties captured in step 3 hold the restored clientId`() {
    val captured = capturedGithub!!
    assertThat(tolgeeProperties.authentication.github).isSameAs(captured)
    assertThat(captured.clientId).isEqualTo(baselineClientId)
  }
}
