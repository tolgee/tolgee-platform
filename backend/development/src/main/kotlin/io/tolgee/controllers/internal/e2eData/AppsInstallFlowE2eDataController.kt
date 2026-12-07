package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope

/** Separate from [AppsE2eDataController] because of ServerAppsLimitGuard. */
@InternalController(["internal/e2e-data/apps-install-flow"])
class AppsInstallFlowE2eDataController(
  testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractAppsE2eDataController(testAppsRemover) {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder

      // Keep at two seeded apps: register-now adds a third, at the ServerAppsLimitGuard community limit.
      seeder.seedApp(organization, "installme", scopes = "translations.view,keys.view")

      val installed = seeder.seedApp(organization, "installed", scopes = "translations.view,keys.view")
      seeder.seedInstall(organization, installed, arrayOf(Scope.TRANSLATIONS_VIEW, Scope.KEYS_VIEW))

      return data.root
    }
}
