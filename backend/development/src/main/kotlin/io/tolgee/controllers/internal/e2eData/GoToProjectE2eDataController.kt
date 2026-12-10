package io.tolgee.controllers.internal.e2eData

import io.tolgee.controllers.internal.InternalController
import io.tolgee.development.testDataBuilder.builders.TestDataBuilder
import io.tolgee.development.testDataBuilder.data.GoToProjectE2eData

@InternalController(["internal/e2e-data/go-to-project"])
class GoToProjectE2eDataController : AbstractE2eDataController() {
  override val testData: TestDataBuilder
    get() = GoToProjectE2eData().root
}
