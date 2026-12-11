package io.tolgee.controllers.internal.e2eData

import io.tolgee.development.testDataBuilder.builders.AppBuilder
import io.tolgee.development.testDataBuilder.builders.AppInstallBuilder
import io.tolgee.development.testDataBuilder.builders.OrganizationBuilder
import io.tolgee.model.enums.Scope
import org.springframework.stereotype.Component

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
      manifestJson =
        AppBuilder.manifestJsonFor(
          appId = id,
          name = appName,
          baseUrl = manifestHost.baseUrlFor(key),
          entry = manifestHost.pageEntryFor(key),
        )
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
}
