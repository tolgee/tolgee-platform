package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope
import org.springframework.web.bind.annotation.GetMapping

/** Seeds installed apps for the installed-apps list e2e spec. Kept apart from [AppsE2eDataController]: see ServerAppsLimitGuard. */
@InternalController(["internal/e2e-data/apps-installed"])
class AppsInstalledE2eDataController(
  private val testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder

      // Granted keys.edit is not in the manifest and requested keys.view is not granted,
      // so the list shows a pending chip and a refresh diffs all three groups.
      val pending = seeder.seedApp(organization, "pending", scopes = "keys.view,translations.view")
      seeder.seedInstall(organization, pending, arrayOf(Scope.TRANSLATIONS_VIEW, Scope.KEYS_EDIT))

      val removable = seeder.seedApp(organization, "removable", scopes = "translations.view")
      seeder.seedInstall(organization, removable, arrayOf(Scope.TRANSLATIONS_VIEW))

      return data.root
    }

  @GetMapping(value = ["/clean"])
  override fun cleanup(): Any? {
    testAppsRemover.removeTestApps()
    return super.cleanup()
  }
}
