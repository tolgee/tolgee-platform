package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.GitIntegrationTestData

@InternalController(["internal/e2e-data/git-integration"])
class GitIntegrationE2eDataController : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() = GitIntegrationTestData().root
}
