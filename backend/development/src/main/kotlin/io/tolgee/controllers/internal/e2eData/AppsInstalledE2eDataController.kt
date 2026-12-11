package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope

/** Separate from [AppsE2eDataController] because of ServerAppsLimitGuard. */
@InternalController(["internal/e2e-data/apps-installed"])
class AppsInstalledE2eDataController(
  testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractAppsE2eDataController(testAppsRemover) {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder

      val scopeDrift = seeder.seedApp(organization, "pending", scopes = "keys.view,translations.view")
      seeder.seedInstall(organization, scopeDrift, arrayOf(Scope.TRANSLATIONS_VIEW, Scope.KEYS_EDIT))

      val removable = seeder.seedApp(organization, "removable", scopes = "translations.view")
      seeder.seedInstall(organization, removable, arrayOf(Scope.TRANSLATIONS_VIEW))

      return data.root
    }
}
