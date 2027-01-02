package io.tolgee.ee.security

import io.tolgee.testing.assert
import org.junit.jupiter.api.Test
import java.io.File

class AdminIpGuardCoverageTest {
  private val repositoryRoot =
    generateSequence(File("").absoluteFile) { it.parentFile }.first { it.resolve("settings.gradle").exists() }

  private val filesResolvingUser =
    PRODUCTION_SOURCES
      .flatMap { repositoryRoot.resolve(it).walkTopDown().filter { file -> file.extension == "kt" } }
      .filter { RESOLVES_USER.containsMatchIn(it.readText()) }
      .filter { it.name !in SERVING_NO_REQUEST + CONSUMING_SINGLE_PURPOSE_LINKS + READING_DATA_FROM_A_TICKET }

  @Test
  fun `every entry point which resolves a user restricts the admin access`() {
    filesResolvingUser
      .filter { "adminIpGuard.restrict(" !in it.readText() }
      .map { it.name }
      .assert
      .describedAs(
        "Pass the authentication through AdminIpGuard.restrict here, or admins keep their privileges anywhere",
      ).isEmpty()
  }

  @Test
  fun `the scan finds the known entry points`() {
    filesResolvingUser.map { it.name }.assert.contains(
      "AuthenticationFilter.kt",
      "WebsocketAuthenticationResolver.kt",
      "QaCheckPreviewWebSocketHandler.kt",
      "SlackSlashCommandController.kt",
    )
  }

  private companion object {
    val PRODUCTION_SOURCES =
      listOf("api", "app", "data", "misc", "security").map { "backend/$it/src/main" } + "ee/backend/app/src/main"

    val RESOLVES_USER =
      """\b(validateToken|validateTicket|tryResolve|TolgeeAuthentication|findBySlackId)\(|[dD]isabledAuthenticationResolver\.resolve"""
        .toRegex()

    val SERVING_NO_REQUEST =
      setOf(
        "TolgeeAuthentication.kt",
        "JwtService.kt",
        "OAuth2AccessTokenResolver.kt",
        "DisabledAuthenticationResolver.kt",
        "SlackUserConnectionService.kt",
        "StartupImportService.kt",
      )

    val CONSUMING_SINGLE_PURPOSE_LINKS = setOf("ImageStorageController.kt", "McpImageUploadUrlService.kt")

    /** The request is authenticated by the filter; the ticket only carries data for the same user. */
    val READING_DATA_FROM_A_TICKET = setOf("UserMfaController.kt")
  }
}
