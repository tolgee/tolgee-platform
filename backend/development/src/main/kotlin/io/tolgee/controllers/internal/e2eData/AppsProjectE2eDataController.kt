package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope

/** Separate from [AppsE2eDataController] because of ServerAppsLimitGuard. */
@InternalController(["internal/e2e-data/apps-project"])
class AppsProjectE2eDataController(
  testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractAppsE2eDataController(testAppsRemover) {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder

      val dash = seeder.seedApp(organization, "dash", scopes = "translations.view")
      seeder.seedInstall(organization, dash, arrayOf(Scope.TRANSLATIONS_VIEW))

      val dashOn = seeder.seedApp(organization, "dash-on", scopes = "translations.view")
      val enabledInstall = seeder.seedInstall(organization, dashOn, arrayOf(Scope.TRANSLATIONS_VIEW))
      data.projectBuilder.addEnabledApp { appInstall = enabledInstall.self }

      return data.root
    }
}
