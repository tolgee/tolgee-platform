package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.AppBuilder
import io.tolgee.development.testDataBuilder.builders.OrganizationBuilder
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.service.apps.AppSecretService
import org.springframework.web.bind.annotation.GetMapping
import java.util.Date

/**
 * Seeds one owned app per detail-view e2e scenario. Separate from [AppsE2eDataController]'s bare
 * data because the community edition caps server-wide registered apps at 3 — seeding these into
 * the register spec's data would make every registration fail the limit check.
 */
@InternalController(["internal/e2e-data/apps-detail"])
class AppsDetailE2eDataController(
  private val testAppsRemover: E2eTestAppsRemover,
  private val manifestHost: E2eAppManifestHost,
) : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder
      seedApp(organization, "rotate-ok")
      seedApp(organization, "rotate-grace")
      seedApp(organization, "rotate-cap", liveSecrets = AppSecretService.MAX_LIVE_SECRETS)
      seedApp(organization, "webhook-ok")
      seedApp(organization, "webhook-fail")
      seedApp(organization, "revoke", expiringSecrets = 1)
      seedApp(organization, "remove")
      return data.root
    }

  @GetMapping(value = ["/clean"])
  override fun cleanup(): Any? {
    testAppsRemover.removeTestApps()
    return super.cleanup()
  }

  private fun seedApp(
    organization: OrganizationBuilder,
    key: String,
    liveSecrets: Int = 1,
    expiringSecrets: Int = 0,
  ) {
    val host = manifestHost.host
    val id = "${E2eTestAppsRemover.TEST_APP_ID_PREFIX}$key"
    val appName = "E2E $key"
    val app =
      organization.addApp {
        appId = id
        name = appName
        baseUrl = "$host/$key"
        manifestUrl = "$host/$key/manifest.json"
        manifestJson = AppBuilder.manifestJsonFor(id, appName)
      }
    repeat(liveSecrets) { app.addSecret { } }
    repeat(expiringSecrets) {
      app.addSecret { expiresAt = Date(System.currentTimeMillis() + EXPIRING_SECRET_TTL_MS) }
    }
  }

  companion object {
    private const val EXPIRING_SECRET_TTL_MS = 24 * 60 * 60 * 1000L
  }
}
