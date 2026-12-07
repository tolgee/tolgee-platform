package io.tolgee.controllers.internal.e2eData

import io.tolgee.development.testDataBuilder.builders.AppBuilder
import io.tolgee.development.testDataBuilder.builders.AppInstallBuilder
import io.tolgee.development.testDataBuilder.builders.OrganizationBuilder
import io.tolgee.model.enums.Scope
import org.springframework.stereotype.Component

/**
 * Seeds registered apps and installs whose manifest URL, base URL and dashboard-page entry all
 * point at [E2eAppManifestHost], so live manifest fetches and the dashboard iframe work end to end.
 */
@Component
class E2eConsumerAppSeeder(
  private val manifestHost: E2eAppManifestHost,
) {
  fun seedApp(
    organization: OrganizationBuilder,
    key: String,
    scopes: String,
  ): AppBuilder {
    val id = "${E2eTestAppsRemover.TEST_APP_ID_PREFIX}$key"
    val appName = "E2E $key"
    return organization.addApp {
      appId = id
      name = appName
      baseUrl = manifestHost.baseUrlFor(key)
      manifestUrl = manifestHost.manifestUrlFor(key)
      manifestJson = dashboardManifestJson(id, appName, key)
      manifestScopes = scopes
    }
  }

  fun seedInstall(
    organization: OrganizationBuilder,
    appBuilder: AppBuilder,
    granted: Array<Scope>,
  ): AppInstallBuilder =
    organization.addAppInstall {
      app = appBuilder.self
      grantedScopes = granted
    }

  private fun dashboardManifestJson(
    id: String,
    name: String,
    key: String,
  ): String =
    "{\"id\":\"$id\",\"name\":\"$name\",\"version\":\"0.1.0\"," +
      "\"baseUrl\":\"${manifestHost.baseUrlFor(key)}\"," +
      "\"modules\":{\"project-dashboard-page\":" +
      "[{\"key\":\"home\",\"title\":\"Home\",\"icon\":\"🏠\",\"entry\":\"${manifestHost.pageEntryFor(key)}\"}]}}"
}
