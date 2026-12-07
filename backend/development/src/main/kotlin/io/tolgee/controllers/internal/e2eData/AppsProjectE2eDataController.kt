package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.AppsTestData
import io.tolgee.model.enums.Scope
import org.springframework.web.bind.annotation.GetMapping

/** Seeds the project-enablement e2e spec: one install left disabled and one enabled for the project. Kept apart from [AppsE2eDataController]: see ServerAppsLimitGuard. */
@InternalController(["internal/e2e-data/apps-project"])
class AppsProjectE2eDataController(
  private val testAppsRemover: E2eTestAppsRemover,
  private val seeder: E2eConsumerAppSeeder,
) : AbstractE2eDataController() {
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

  @GetMapping(value = ["/clean"])
  override fun cleanup(): Any? {
    testAppsRemover.removeTestApps()
    return super.cleanup()
  }
}
