package io.tolgee.controllers

import io.tolgee.fixtures.andAssertThatJson
import io.tolgee.fixtures.andIsOk
import io.tolgee.fixtures.node
import io.tolgee.testing.AbstractControllerTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc

@SpringBootTest
@AutoConfigureMockMvc
class ConfigurationControllerTest : AbstractControllerTest() {
  @BeforeEach
  fun setup() {
    initProperties()
  }

  @AfterEach
  fun resetGitIntegration() {
    setGitHubApp(null)
  }

  private fun initProperties() {
    machineTranslationProperties.freeCreditsAmount = 1000
    awsMachineTranslationProperties.accessKey = "dummy"
    awsMachineTranslationProperties.defaultEnabled = false
    awsMachineTranslationProperties.secretKey = "dummy"
    googleMachineTranslationProperties.apiKey = "dummy"
    googleMachineTranslationProperties.defaultEnabled = true
    awsMachineTranslationProperties.defaultPrimary = true
    googleMachineTranslationProperties.defaultPrimary = false
  }

  @Test
  fun `returns correct services public config`() {
    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("machineTranslationServices") {
        node("services") {
          node("AWS") {
            node("enabled").isEqualTo(true)
            node("defaultEnabledForProject").isEqualTo(false)
          }
          node("GOOGLE") {
            node("enabled").isEqualTo(true)
            node("defaultEnabledForProject").isEqualTo(true)
          }
        }
      }
    }
  }

  @Test
  fun `says whether the GitHub App of the Git integration is configured, without its secrets`() {
    performGet("/api/public/configuration").andIsOk.andAssertThatJson {
      node("git.github.enabled").isEqualTo(false)
      node("git.github.appSlug").isNull()
    }

    setGitHubApp("configured")

    val response = performGet("/api/public/configuration").andIsOk
    response.andAssertThatJson {
      node("git.github.enabled").isEqualTo(true)
      node("git.github.appSlug").isEqualTo("configured-app-slug")
    }
    val body = response.andReturn().response.contentAsString
    assertThat(body).doesNotContain("configured-private-key").doesNotContain("configured-client-secret")
  }

  private fun setGitHubApp(prefix: String?) {
    val github = tolgeeProperties.git.github
    github.appId = prefix?.let { "$it-app-id" }
    github.appSlug = prefix?.let { "$it-app-slug" }
    github.privateKey = prefix?.let { "$it-private-key" }
    github.clientId = prefix?.let { "$it-client-id" }
    github.clientSecret = prefix?.let { "$it-client-secret" }
  }
}
