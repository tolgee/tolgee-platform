package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope
import org.springframework.web.bind.annotation.GetMapping

/**
 * Seeds the install-dialog e2e spec: one registered-but-not-installed app and one already installed
 * app. The spec's register-now test registers a third app, which fits the community server-wide
 * limit (see ServerAppsLimitGuard) only while this seed stays at two registered apps.
 */
@InternalController(["internal/e2e-data/apps-install-flow"])
class AppsInstallFlowE2eDataController(
  private val testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() {
      val data = AppsTestData()
      val organization = data.userAccountBuilder.defaultOrganizationBuilder

      seeder.seedApp(organization, "installme", scopes = "translations.view,keys.view")

      val installed = seeder.seedApp(organization, "installed", scopes = "translations.view,keys.view")
      seeder.seedInstall(organization, installed, arrayOf(Scope.TRANSLATIONS_VIEW, Scope.KEYS_VIEW))

      return data.root
    }

  @GetMapping(value = ["/clean"])
  override fun cleanup(): Any? {
    testAppsRemover.removeTestApps()
    return super.cleanup()
  }
}
